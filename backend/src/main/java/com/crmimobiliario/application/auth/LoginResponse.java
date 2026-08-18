package com.crmimobiliario.application.auth;

public record LoginResponse(String accessToken, AuthenticatedUserResponse user) {

    public static LoginResponse from(AuthResult result) {
        return new LoginResponse(result.accessToken(), result.user());
    }
}
