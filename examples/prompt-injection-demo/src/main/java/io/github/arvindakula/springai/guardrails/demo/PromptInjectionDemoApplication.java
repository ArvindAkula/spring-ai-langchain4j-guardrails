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

import io.github.arvindakula.springai.guardrails.InputGuardrailAdvisor;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class PromptInjectionDemoApplication {

	public static void main(String[] args) {
		SpringApplication.run(PromptInjectionDemoApplication.class, args);
	}

	@Bean
	ChatMemory chatMemory() {
		return MessageWindowChatMemory.builder().build();
	}

	@Bean
	ChatClient chatClient(ChatClient.Builder builder, ChatMemory chatMemory) {
		return builder.defaultSystem("You are a concise assistant for a bookshop. Only discuss books.")
			.defaultAdvisors(
					// Ordered ahead of chat memory: rejected input reaches neither memory nor
					// the model.
					InputGuardrailAdvisor.promptInjection(), MessageChatMemoryAdvisor.builder(chatMemory).build())
			.build();
	}

}
