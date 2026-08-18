package com.crmimobiliario.shared.exception;

/**
 * Credenciais inválidas ou token de autenticação inválido/expirado.
 */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
