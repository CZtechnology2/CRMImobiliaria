package com.crmimobiliario.shared.exception;

/**
 * Violação de unicidade de negócio (ex.: e-mail ou slug já cadastrado).
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
