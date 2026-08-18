package com.crmimobiliario.shared.exception;

/**
 * Exceção base para violações de regra de negócio. Camadas de domínio e
 * aplicação devem lançar subtipos desta classe em vez de exceções genéricas.
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }

    public BusinessException(String message, Throwable cause) {
        super(message, cause);
    }
}
