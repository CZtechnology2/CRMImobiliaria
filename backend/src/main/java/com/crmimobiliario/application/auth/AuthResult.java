package com.crmimobiliario.application.auth;

/**
 * Resultado interno de uma operação de autenticação. O refresh token é
 * mantido separado da resposta HTTP porque vai em um cookie HttpOnly, nunca
 * no corpo JSON.
 */
public record AuthResult(String accessToken, String rawRefreshToken, AuthenticatedUserResponse user) {
}
