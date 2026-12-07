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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.GuardrailRefusal;
import org.springframework.util.Assert;

/**
 * Decides what the caller sees when an input guardrail rejects the user message. Either
 * way, the request is not passed down the advisor chain.
 */
@FunctionalInterface
public interface GuardrailViolationHandler {

	/**
	 * Handles a rejected request, either by returning a response in place of the model's or
	 * by throwing.
	 * @param request the rejected request
	 * @param violation why the request was rejected
	 * @return the response to return to the caller
	 */
	ChatClientResponse handle(ChatClientRequest request, GuardrailViolation violation);

	/**
	 * Throws {@link InputGuardrailViolationException}. This is the default, because a
	 * rejection cannot then be mistaken for an answer from the model.
	 */
	static GuardrailViolationHandler throwException() {
		return (request, violation) -> {
			throw new InputGuardrailViolationException(violation);
		};
	}

	/**
	 * Returns a fixed assistant message in place of the model's response, marked as a
	 * {@link GuardrailRefusal}. Spring AI then treats it as a refusal rather than an
	 * answer: {@code ChatClient.entity(...)} throws {@code GuardrailRefusalException} and
	 * {@code StructuredOutputValidationAdvisor} does not ask the model again. The response
	 * context also carries the {@link GuardrailViolation} under
	 * {@link InputGuardrailAdvisor#VIOLATION_CONTEXT_KEY}.
	 * @param message the assistant message to return
	 */
	static GuardrailViolationHandler respondWith(String message) {
		Assert.hasText(message, "message must not be empty");
		return (request, violation) -> {
			Map<String, @Nullable Object> context = new HashMap<>(request.context());
			context.put(InputGuardrailAdvisor.VIOLATION_CONTEXT_KEY, violation);
			ChatResponse chatResponse = ChatResponse.builder()
				.generations(List.of(GuardrailRefusal.generation(message)))
				.build();
			return ChatClientResponse.builder().chatResponse(chatResponse).context(context).build();
		};
	}

}
