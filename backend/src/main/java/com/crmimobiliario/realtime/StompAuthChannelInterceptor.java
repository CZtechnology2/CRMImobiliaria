package com.crmimobiliario.realtime;

import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.security.JwtTokenProvider;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Autentica o handshake STOMP com o mesmo JWT do REST. A requisição HTTP de
 * upgrade para WebSocket em si é liberada em {@code SecurityConfig} (o
 * navegador não permite setar o header Authorization nela); a autenticação
 * de verdade acontece aqui, no primeiro frame STOMP CONNECT, que já viaja
 * dentro do socket e pode carregar headers customizados. CONNECT sem token
 * válido é rejeitado — nunca existe sessão STOMP anônima, e o principal
 * resolvido aqui é o mesmo usado por {@code convertAndSendToUser} para achar
 * a fila privada do usuário.
 */
@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private final JwtTokenProvider jwtTokenProvider;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || !StompCommand.CONNECT.equals(accessor.getCommand())) {
            return message;
        }

        String token = extractToken(accessor);
        if (token == null) {
            throw new MessagingException("Conexão recusada: token ausente");
        }
        try {
            Claims claims = jwtTokenProvider.parseClaims(token);
            accessor.setUser(buildAuthentication(claims));
        } catch (RuntimeException ex) {
            throw new MessagingException("Conexão recusada: token inválido ou expirado", ex);
        }
        return message;
    }

    private Authentication buildAuthentication(Claims claims) {
        UUID userId = UUID.fromString(claims.getSubject());
        String tenantIdRaw = claims.get("tenantId", String.class);
        UUID tenantId = (tenantIdRaw == null || tenantIdRaw.isBlank()) ? null : UUID.fromString(tenantIdRaw);
        String role = claims.get("role", String.class);
        String email = claims.get("email", String.class);
        String name = claims.get("name", String.class);

        @SuppressWarnings("unchecked")
        List<String> permissions = claims.get("permissions", List.class);
        List<SimpleGrantedAuthority> authorities = permissions == null
                ? List.of()
                : permissions.stream().map(SimpleGrantedAuthority::new).toList();

        AuthenticatedUser principal = new AuthenticatedUser(userId, tenantId, role, email, name);
        return new UsernamePasswordAuthenticationToken(principal, null, authorities);
    }

    private String extractToken(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }
}
