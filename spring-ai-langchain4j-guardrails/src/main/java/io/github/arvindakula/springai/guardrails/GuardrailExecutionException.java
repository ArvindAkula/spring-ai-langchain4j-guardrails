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

import org.jspecify.annotations.Nullable;

/**
 * Thrown when an input guardrail fails to produce a verdict, for example because it threw
 * an exception or returned {@code null}. The advisor fails closed: the request never
 * reaches the chat model.
 */
public class GuardrailExecutionException extends RuntimeException {

	private final String guardrailName;

	public GuardrailExecutionException(String guardrailName, String message, @Nullable Throwable cause) {
		super("Input guardrail " + guardrailName + " failed: " + message, cause);
		this.guardrailName = guardrailName;
	}

	public String getGuardrailName() {
		return this.guardrailName;
	}

}
