package org.ikigaidigital.adapter.in.web;

import org.ikigaidigital.application.IdempotencyKeyReusedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Standard errors such as a missing header become 400 problem details through Spring Boot
 * ({@code spring.mvc.problemdetails.enabled}); this adds the one error of our own.
 */
@RestControllerAdvice
class ApiExceptionHandler {

    @ExceptionHandler(IdempotencyKeyReusedException.class)
    ProblemDetail idempotencyKeyReused(IdempotencyKeyReusedException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
        problem.setTitle("Idempotency key reused");
        return problem;
    }
}
