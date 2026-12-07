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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps guardrail outcomes to problem responses. Neither the response nor the log echoes
 * the user input.
 */
@RestControllerAdvice
class GuardrailExceptionHandler {

	static final String REJECTED_DETAIL = "The message was rejected by an input guardrail.";

	static final String UNAVAILABLE_DETAIL = "Input screening is unavailable. Please try again later.";

	private static final Logger logger = LoggerFactory.getLogger(GuardrailExceptionHandler.class);

	@ExceptionHandler
	ProblemDetail handle(InputGuardrailViolationException ex) {
		logger.info("Rejected chat request: guardrail={}", ex.getViolation().guardrailName());
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, REJECTED_DETAIL);
		problem.setTitle("Request rejected");
		return problem;
	}

	@ExceptionHandler
	ProblemDetail handle(GuardrailExecutionException ex) {
		logger.error("Input guardrail {} failed; request was not sent to the model", ex.getGuardrailName(), ex);
		return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, UNAVAILABLE_DETAIL);
	}

}
