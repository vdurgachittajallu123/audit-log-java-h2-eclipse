
package com.example.auditlog.api;

import jakarta.validation.ConstraintViolationException;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRequest(
            IllegalArgumentException e) {

        return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> invalidRequest(
            MethodArgumentNotValidException e) {

        return ResponseEntity.badRequest()
                .body(Map.of(
                    "error",
                    "Required fields are missing or invalid"
                ));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Map<String, String>> constraintViolation(
            ConstraintViolationException e) {

        return ResponseEntity.badRequest()
                .body(Map.of(
                    "error",
                    "Request parameters or headers are invalid"
                ));
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Map<String, String>> methodValidation(
            HandlerMethodValidationException e) {

        return ResponseEntity.badRequest()
                .body(Map.of(
                    "error",
                    "Request parameters or headers are invalid"
                ));
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<Map<String, String>> missingHeader(
            MissingRequestHeaderException e) {

        return ResponseEntity.badRequest()
                .body(Map.of(
                    "error",
                    "Required request header is missing"
                ));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> unreadableRequest(
            HttpMessageNotReadableException e) {

        return ResponseEntity.badRequest()
                .body(Map.of(
                    "error",
                    "Request body is missing or contains invalid JSON"
                ));
    }
}
