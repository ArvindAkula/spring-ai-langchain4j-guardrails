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

package io.github.arvindakula.springai.guardrails.demo;

import io.github.arvindakula.springai.guardrails.GuardrailExecutionException;
import io.github.arvindakula.springai.guardrails.InputGuardrailViolationException;
import reactor.core.publisher.Flux;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/chat")
class ChatController {

	private static final String CONVERSATION_HEADER = "X-Conversation-Id";

	private final ChatClient chatClient;

	ChatController(ChatClient chatClient) {
		this.chatClient = chatClient;
	}

	@PostMapping
	ChatReply chat(@RequestBody ChatRequest request,
			@RequestHeader(name = CONVERSATION_HEADER, defaultValue = "default") String conversationId) {
		String reply = this.chatClient.prompt()
			.user(request.message())
			.advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
			.call()
			.content();
		return new ChatReply(reply);
	}

	/**
	 * Streams the reply as server-sent events. A rejected message ends the stream with a
	 * single {@code rejected} event, since the response is already committed by then.
	 */
	@PostMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	Flux<ServerSentEvent<String>> stream(@RequestBody ChatRequest request,
			@RequestHeader(name = CONVERSATION_HEADER, defaultValue = "default") String conversationId) {
		return this.chatClient.prompt()
			.user(request.message())
			.advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
			.stream()
			.content()
			.map(chunk -> ServerSentEvent.builder(chunk).build())
			.onErrorResume(InputGuardrailViolationException.class,
					ex -> Flux.just(event("rejected", GuardrailExceptionHandler.REJECTED_DETAIL)))
			.onErrorResume(GuardrailExecutionException.class,
					ex -> Flux.just(event("unavailable", GuardrailExceptionHandler.UNAVAILABLE_DETAIL)));
	}

	private static ServerSentEvent<String> event(String name, String data) {
		return ServerSentEvent.builder(data).event(name).build();
	}

	record ChatRequest(String message) {
	}

	record ChatReply(String reply) {
	}

}
