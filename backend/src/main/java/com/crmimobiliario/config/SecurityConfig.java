package com.crmimobiliario.config;

import com.crmimobiliario.security.JwtAuthenticationFilter;
import com.crmimobiliario.security.JwtTokenProvider;
import com.crmimobiliario.security.RateLimitFilter;
import com.crmimobiliario.security.RestAccessDeniedHandler;
import com.crmimobiliario.security.RestAuthenticationEntryPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    // "/ws/**" fica público na malha HTTP porque o navegador não consegue
    // setar Authorization no upgrade WebSocket em si; a autenticação de
    // verdade acontece no primeiro frame STOMP CONNECT, em
    // realtime.StompAuthChannelInterceptor — nunca existe sessão anônima.
    private static final String[] PUBLIC_PATHS = {
            "/api/v1/health",
            "/api/v1/auth/register-tenant",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/api/v1/auth/logout",
            "/api/v1/webhooks/ingest/**",
            "/api/v1/appointments/calendar/*.ics",
            "/api/v1/webhooks/whatsapp/**",
            "/api/v1/webhooks/meta",
            "/ws/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/api-docs/**"
    };

    private final JwtTokenProvider jwtTokenProvider;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;
    private final RateLimitFilter rateLimitFilter;

    // Navegadores enviam o header Origin em toda requisição não-GET/HEAD,
    // mesmo quando é a própria origem (não é exclusivo de chamada
    // cross-origin) — o Spring Security rejeita com 403 "Invalid CORS
    // request" se esse Origin não bater com um padrão permitido aqui, mesmo
    // sendo o mesmo domínio da página. Por isso a lista precisa incluir todo
    // domínio público de verdade usado para acessar o sistema (túnel,
    // domínio próprio etc.), não só localhost.
    @Value("#{'${app.security.allowed-origins}'.split(',')}")
    private List<String> allowedOriginPatterns;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .anyRequest().authenticated())
                // JwtAuthenticationFilter.class precisa já ter uma posição
                // registrada ANTES de ser usado como referência abaixo — por
                // isso esta chamada vem primeiro, mesmo rateLimitFilter
                // rodando antes dela em tempo de execução (a ordem das
                // chamadas aqui não é a ordem de execução, só de registro).
                .addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider), UsernamePasswordAuthenticationFilter.class)
                // rateLimitFilter roda primeiro de propósito: cobre também
                // as rotas públicas (login, cadastro de tenant, webhooks),
                // que nunca passam por JwtAuthenticationFilter de verdade.
                .addFilterBefore(rateLimitFilter, JwtAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(allowedOriginPatterns);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
