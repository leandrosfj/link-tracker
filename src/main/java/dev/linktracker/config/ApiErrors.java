package dev.linktracker.config;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class ApiErrors {
  private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);

  @ExceptionHandler(IllegalArgumentException.class)
  ProblemDetail invalid(IllegalArgumentException error) {
    return ProblemDetail.forStatusAndDetail(
        HttpStatus.BAD_REQUEST, error.getMessage() == null ? "Invalid input." : error.getMessage());
  }

  @ExceptionHandler(ConstraintViolationException.class)
  ProblemDetail invalidConstraint() {
    return ProblemDetail.forStatusAndDetail(
        HttpStatus.BAD_REQUEST, "One or more values are outside the allowed range.");
  }

  @ExceptionHandler(DataAccessException.class)
  ProblemDetail unavailable(DataAccessException error) {
    log.warn("database_operation_failed type={}", error.getClass().getSimpleName());
    return ProblemDetail.forStatusAndDetail(
        HttpStatus.SERVICE_UNAVAILABLE, "Storage is temporarily unavailable. Try again shortly.");
  }
}
