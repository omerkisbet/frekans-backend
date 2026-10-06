package com.frekans.backend.security.signature;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNAUTHORIZED)
public class SosSignatureException extends SecurityException {

    public SosSignatureException(String message) {
        super(message);
    }

    public SosSignatureException(
            String message,
            Throwable cause
    ) {
        super(message, cause);
    }
}