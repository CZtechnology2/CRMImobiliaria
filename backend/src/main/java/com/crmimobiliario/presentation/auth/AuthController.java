package com.crmimobiliario.presentation.auth;

import com.crmimobiliario.application.auth.AuthResult;
import com.crmimobiliario.application.auth.AuthService;
import com.crmimobiliario.application.auth.AuthenticatedUserResponse;
import com.crmimobiliario.application.auth.LoginRequest;
import com.crmimobiliario.application.auth.LoginResponse;
import com.crmimobiliario.application.auth.RegisterTenantRequest;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.UnauthorizedException;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticação", description = "Cadastro de tenant, login, refresh e logout")
public class AuthController {

    private static final String REFRESH_COOKIE_NAME = "refresh_token";
    private static final String REFRESH_COOKIE_PATH = "/api/v1/auth";
    private static final Duration REFRESH_COOKIE_TTL = Duration.ofDays(30);

    private final AuthService authService;

    @Value("${app.security.cookie-secure:false}")
    private boolean cookieSecure;

    @PostMapping("/register-tenant")
    public ResponseEntity<LoginResponse> registerTenant(@Valid @RequestBody RegisterTenantRequest request) {
        return respondWithSession(authService.registerTenant(request));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return respondWithSession(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(HttpServletRequest servletRequest) {
        String rawRefreshToken = findRefreshCookie(servletRequest);
        if (rawRefreshToken == null) {
            throw new UnauthorizedException("Sessão expirada, faça login novamente");
        }
        return respondWithSession(authService.refresh(rawRefreshToken));
    }

    @GetMapping("/me")
    public AuthenticatedUserResponse me(@AuthenticationPrincipal AuthenticatedUser actor) {
        return authService.getCurrentUser(actor);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest servletRequest) {
        String rawRefreshToken = findRefreshCookie(servletRequest);
        if (rawRefreshToken != null) {
            authService.logout(rawRefreshToken);
        }
        ResponseCookie expired = buildRefreshCookie("", Duration.ZERO);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, expired.toString()).build();
    }

    private ResponseEntity<LoginResponse> respondWithSession(AuthResult result) {
        ResponseCookie cookie = buildRefreshCookie(result.rawRefreshToken(), REFRESH_COOKIE_TTL);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(LoginResponse.from(result));
    }

    private ResponseCookie buildRefreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, value)
                .httpOnly(true)
                .secure(cookieSecure)
                .path(REFRESH_COOKIE_PATH)
                .sameSite("Lax")
                .maxAge(maxAge)
                .build();
    }

    private String findRefreshCookie(jakarta.servlet.http.HttpServletRequest servletRequest) {
        Cookie[] cookies = servletRequest.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (REFRESH_COOKIE_NAME.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
