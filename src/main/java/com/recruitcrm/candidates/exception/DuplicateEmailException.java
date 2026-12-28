package com.recruitcrm.candidates.exception;

public class DuplicateEmailException extends RuntimeException {
    public DuplicateEmailException(String email) {
        super("An active candidate with email '" + email + "' already exists");
    }
}
