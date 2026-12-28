package com.recruitcrm.candidates.exception;

public class OptimisticConflictException extends RuntimeException {
    public OptimisticConflictException(String message) {
        super(message);
    }
}
