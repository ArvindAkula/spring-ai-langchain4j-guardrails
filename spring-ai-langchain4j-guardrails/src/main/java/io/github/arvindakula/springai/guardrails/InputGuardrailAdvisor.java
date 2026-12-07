/*
 * Copyright 2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.github.arvindakula.springai.guardrails;

import java.util.List;

import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailResult;
import dev.langchain4j.guardrails.PatternBasedPromptInjectionGuardrail;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * A Spring AI advisor that screens the user message with one or more LangChain4j
 * {@link InputGuardrail}s before the request goes further down the advisor chain.
 * <p>
 * Only the text of the last user message in the prompt (the current turn) is screened.
 * System messages, chat memory, retrieved documents, tool results and media are not.
 * <p>
 * Guardrails run in order:
 * <ul>
 * <li>The first failure, fatal or not, rejects the request and the remaining guardrails
 * are skipped. This differs from LangChain4j AI services, which keep running after a
 * non-fatal failure.</li>
 * <li>A guardrail that rewrites the text ({@code successWith}) passes the rewritten text to
 * the next guardrail, and to the model.</li>
 * <li>A guardrail that throws or returns {@code null} causes a
 * {@link GuardrailExecutionException}: the advisor fails closed.</li>
 * </ul>
 * A rejected request is handed to the {@link GuardrailViolationHandler} and is never
 * passed down the chain, so it reaches neither the chat model nor any advisor ordered
 * after this one.
 * <p>
 * The {@link #DEFAULT_ORDER default order} runs this advisor before chat memory advisors,
 * so rejected input is not written to memory.
 * <p>
 * This advisor never logs the user input. Note that the released
 * {@link PatternBasedPromptInjectionGuardrail} logs the matched input itself at
 * {@code WARN}; turn its logger off if the input must not reach your logs.
 */
public final class InputGuardrailAdvisor implements CallAdvisor, StreamAdvisor {

	/**
	 * Runs ahead of {@link Advisor#DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER}, so a rejected
	 * message is never written to chat memory.
	 */
	public static final int DEFAULT_ORDER = Advisor.DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER - 100;

	/**
	 * Context key holding the {@link GuardrailViolation} on a response produced by
	 * {@link GuardrailViolationHandler#respondWith(String)}.
	 */
	public static final String VIOLATION_CONTEXT_KEY = InputGuardrailAdvisor.class.getName() + ".violation";

	private static final Logger logger = LoggerFactory.getLogger(InputGuardrailAdvisor.class);

	private final List<InputGuardrail> guardrails;

	private final GuardrailViolationHandler violationHandler;

	private final int order;

	private final Scheduler scheduler;

	private InputGuardrailAdvisor(List<InputGuardrail> guardrails, GuardrailViolationHandler violationHandler,
			int order, Scheduler scheduler) {
		this.guardrails = List.copyOf(guardrails);
		this.violationHandler = violationHandler;
		this.order = order;
		this.scheduler = scheduler;
	}

	/**
	 * Creates an advisor that screens input with LangChain4j's
	 * {@link PatternBasedPromptInjectionGuardrail} and throws
	 * {@link InputGuardrailViolationException} on a match.
	 */
	public static InputGuardrailAdvisor promptInjection() {
		return builder().build();
	}

	public static Builder builder() {
		return new Builder();
	}

	@Override
	public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
		Screening screening = screen(request);
		if (screening.violation() != null) {
			return this.violationHandler.handle(request, screening.violation());
		}
		return chain.nextCall(screening.request());
	}

	@Override
	public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
		// Guardrails may block (an LLM-based classifier does), so screen off the caller's
		// thread, and only once the stream is subscribed to.
		return Mono.fromCallable(() -> screen(request))
			.subscribeOn(this.scheduler)
			.flatMapMany(screening -> (screening.violation() != null)
					? Flux.just(this.violationHandler.handle(request, screening.violation()))
					: chain.nextStream(screening.request()));
	}

	private Screening screen(ChatClientRequest request) {
		String originalText = request.prompt().getUserMessage().getText();
		if (!StringUtils.hasText(originalText)) {
			return new Screening(request, null);
		}

		String text = originalText;
		for (InputGuardrail guardrail : this.guardrails) {
			String guardrailName = guardrail.getClass().getSimpleName();
			InputGuardrailResult result = validate(guardrail, guardrailName, text);
			if (!result.isSuccess()) {
				GuardrailViolation violation = GuardrailViolation.from(guardrailName, result);
				logger.debug("User input rejected by {} (fatal={})", guardrailName, violation.fatal());
				return new Screening(request, violation);
			}
			if (result.hasRewrittenResult()) {
				text = result.successfulText();
			}
		}

		if (text.equals(originalText)) {
			return new Screening(request, null);
		}
		ChatClientRequest rewritten = request.mutate().prompt(request.prompt().augmentUserMessage(text)).build();
		return new Screening(rewritten, null);
	}

	private static InputGuardrailResult validate(InputGuardrail guardrail, String guardrailName, String text) {
		InputGuardrailResult result;
		try {
			result = guardrail.validate(dev.langchain4j.data.message.UserMessage.from(text));
		}
		catch (RuntimeException ex) {
			throw new GuardrailExecutionException(guardrailName, ex.getClass().getSimpleName(), ex);
		}
		if (result == null) {
			throw new GuardrailExecutionException(guardrailName, "returned no result", null);
		}
		return result;
	}

	@Override
	public String getName() {
		return InputGuardrailAdvisor.class.getSimpleName();
	}

	@Override
	public int getOrder() {
		return this.order;
	}

	private record Screening(ChatClientRequest request, @Nullable GuardrailViolation violation) {
	}

	public static final class Builder {

		private List<InputGuardrail> guardrails = List.of(new PatternBasedPromptInjectionGuardrail());

		private GuardrailViolationHandler violationHandler = GuardrailViolationHandler.throwException();

		private int order = DEFAULT_ORDER;

		private Scheduler scheduler = Schedulers.boundedElastic();

		private Builder() {
		}

		/**
		 * Sets the guardrails to run, in order. Defaults to a single
		 * {@link PatternBasedPromptInjectionGuardrail}.
		 */
		public Builder guardrails(InputGuardrail... guardrails) {
			return guardrails(List.of(guardrails));
		}

		public Builder guardrails(List<InputGuardrail> guardrails) {
			Assert.notEmpty(guardrails, "guardrails must not be empty");
			Assert.noNullElements(guardrails, "guardrails must not contain null elements");
			this.guardrails = guardrails;
			return this;
		}

		/**
		 * Sets what happens to a rejected request. Defaults to
		 * {@link GuardrailViolationHandler#throwException()}.
		 */
		public Builder violationHandler(GuardrailViolationHandler violationHandler) {
			Assert.notNull(violationHandler, "violationHandler must not be null");
			this.violationHandler = violationHandler;
			return this;
		}

		public Builder order(int order) {
			this.order = order;
			return this;
		}

		/**
		 * Sets the scheduler guardrails run on when streaming. Defaults to
		 * {@link Schedulers#boundedElastic()}.
		 */
		public Builder scheduler(Scheduler scheduler) {
			Assert.notNull(scheduler, "scheduler must not be null");
			this.scheduler = scheduler;
			return this;
		}

		public InputGuardrailAdvisor build() {
			return new InputGuardrailAdvisor(this.guardrails, this.violationHandler, this.order, this.scheduler);
		}

	}

}
