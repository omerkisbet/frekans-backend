package com.frekans.backend.common.exception;

import java.util.UUID;

public class SosMessageNotFoundException extends RuntimeException {

    public SosMessageNotFoundException(UUID messageId) {
        super("SOS mesajı bulunamadı: " + messageId);
    }
}