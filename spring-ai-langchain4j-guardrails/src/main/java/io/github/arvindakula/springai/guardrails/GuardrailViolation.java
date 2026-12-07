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

import dev.langchain4j.guardrail.GuardrailResult;
import dev.langchain4j.guardrail.InputGuardrailResult;

/**
 * Describes why a user message was rejected by an input guardrail.
 * <p>
 * Deliberately carries no copy of the rejected input, so it is safe to log or to return
 * to callers.
 *
 * @param guardrailName simple class name of the guardrail that rejected the input
 * @param messages failure messages reported by the guardrail
 * @param fatal whether the guardrail reported the failure as fatal
 */
public record GuardrailViolation(String guardrailName, List<String> messages, boolean fatal) {

	public GuardrailViolation {
		messages = List.copyOf(messages);
	}

	static GuardrailViolation from(String guardrailName, InputGuardrailResult result) {
		List<String> messages = result.failures().stream().map(GuardrailResult.Failure::message).toList();
		return new GuardrailViolation(guardrailName, messages, result.isFatal());
	}

}
