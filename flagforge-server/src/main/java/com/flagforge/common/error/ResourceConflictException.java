package com.flagforge.common.error;

import org.springframework.http.HttpStatus;

public class ResourceConflictException extends AppException {
    public ResourceConflictException(String message) {
        super(message, HttpStatus.CONFLICT);
    }
}
