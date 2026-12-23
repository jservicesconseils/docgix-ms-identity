package ca.docgix.identity.common;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class ApiExceptionHandler {

    public record ErrorBody(Instant timestamp, String code, String message) {
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorBody> handle(ApiException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ErrorBody(Instant.now(), ex.getCode(), ex.getMessage()));
    }
}
