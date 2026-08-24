package com.frekans.backend.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(SosMessageNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(
            SosMessageNotFoundException exception,
            HttpServletRequest request
    ) {
        ApiErrorResponse response =new ApiErrorResponse(Instant.now(), HttpStatus.NOT_FOUND.value(), HttpStatus.NOT_FOUND.getReasonPhrase(),
                exception.getMessage(),
                request.getRequestURI(),
                Map.of()
        );

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException exception, HttpServletRequest request
    ) {
        Map<String, String> errors =new LinkedHashMap<>();

        exception.getBindingResult().getFieldErrors().forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()
                        )
                );

        ApiErrorResponse response =new ApiErrorResponse(
                Instant.now(),
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "The request was unsuccessful",
                request.getRequestURI(),
                errors
        );

        return ResponseEntity.badRequest().body(response);
    }

    /**
     * Gecersiz query/path parametresi (ornegin status=FOO veya bozuk bir since degeri)
     * 500 yerine kontrollu bir 400 uretir.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception,
            HttpServletRequest request
    ) {
        Map<String, String> errors =new LinkedHashMap<>();
        errors.put(exception.getName(), describeExpectedValue(exception));

        ApiErrorResponse response =new ApiErrorResponse(
                Instant.now(),
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "The request was unsuccessful",
                request.getRequestURI(),
                errors
        );

        return ResponseEntity.badRequest().body(response);
    }

    private String describeExpectedValue(MethodArgumentTypeMismatchException exception) {
        Class<?> requiredType =exception.getRequiredType();

        if (requiredType !=null &&requiredType.isEnum()) {
            String allowedValues =Arrays.stream(requiredType.getEnumConstants()).map(Object::toString).collect(Collectors.joining(", "));

            return "Gecersiz deger: '" +exception.getValue() +"'. Izin verilen degerler: " +allowedValues;
        }

        String typeName =requiredType ==null
                ?"beklenen tip"
                :requiredType.getSimpleName();

        return "Gecersiz deger: '" +exception.getValue() +"'. Beklenen tip: " +typeName;
    }
}