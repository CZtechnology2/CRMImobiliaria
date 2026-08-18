package com.crmimobiliario.application.auth;

import com.crmimobiliario.domain.auth.RefreshToken;
import com.crmimobiliario.domain.pipeline.PipelineStage;
import com.crmimobiliario.domain.tenant.Tenant;
import com.crmimobiliario.domain.user.Permission;
import com.crmimobiliario.domain.user.Role;
import com.crmimobiliario.domain.user.RolePermissions;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.domain.user.UserStatus;
import com.crmimobiliario.infrastructure.persistence.PipelineStageJpaRepository;
import com.crmimobiliario.infrastructure.persistence.RefreshTokenJpaRepository;
import com.crmimobiliario.infrastructure.persistence.TenantJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.infrastructure.security.TenantContext;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.security.JwtTokenProvider;
import com.crmimobiliario.shared.Slugify;
import com.crmimobiliario.shared.TokenGenerator;
import com.crmimobiliario.shared.TokenHasher;
import com.crmimobiliario.shared.exception.ConflictException;
import com.crmimobiliario.shared.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(30);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TenantJpaRepository tenantJpaRepository;
    private final UserJpaRepository userJpaRepository;
    private final RefreshTokenJpaRepository refreshTokenJpaRepository;
    private final PipelineStageJpaRepository pipelineStageJpaRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Transactional(readOnly = true)
    public AuthenticatedUserResponse getCurrentUser(AuthenticatedUser actor) {
        User user = userJpaRepository.findById(actor.userId())
                .orElseThrow(() -> new UnauthorizedException("Sessão expirada, faça login novamente"));
        Set<Permission> permissions = RolePermissions.of(user.getRole());
        return new AuthenticatedUserResponse(
                user.getId(), user.getName(), user.getEmail(), user.getRole().name(), user.getTenantId(),
                permissions.stream().map(Enum::name).sorted().toList(), user.getCalendarToken());
    }

    @Transactional
    public AuthResult registerTenant(RegisterTenantRequest request) {
        if (userJpaRepository.existsByEmail(request.adminEmail())) {
            throw new ConflictException("Já existe uma conta com este e-mail");
        }

        Tenant tenant = new Tenant();
        tenant.setName(request.tenantName());
        tenant.setSlug(generateUniqueSlug(request.tenantName()));
        tenant.setWebhookToken(TokenGenerator.generate());
        tenant = tenantJpaRepository.save(tenant);

        TenantContext.set(tenant.getId());
        seedDefaultPipeline(tenant.getId());

        User admin = new User();
        admin.setTenantId(tenant.getId());
        admin.setName(request.adminName());
        admin.setEmail(request.adminEmail());
        admin.setPasswordHash(passwordEncoder.encode(request.adminPassword()));
        admin.setRole(Role.TENANT_ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        admin.setCalendarToken(TokenGenerator.generate());
        admin = userJpaRepository.save(admin);

        return issueTokens(admin);
    }

    @Transactional
    public AuthResult login(LoginRequest request) {
        User user = userJpaRepository.findByEmail(request.email())
                .orElseThrow(() -> new UnauthorizedException("E-mail ou senha inválidos"));

        if (user.getStatus() != UserStatus.ACTIVE || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("E-mail ou senha inválidos");
        }

        TenantContext.set(user.getTenantId());
        return issueTokens(user);
    }

    @Transactional
    public AuthResult refresh(String rawRefreshToken) {
        RefreshToken stored = refreshTokenJpaRepository.findByTokenHash(TokenHasher.sha256Hex(rawRefreshToken))
                .filter(RefreshToken::isValid)
                .orElseThrow(() -> new UnauthorizedException("Sessão expirada, faça login novamente"));

        User user = userJpaRepository.findById(stored.getUserId())
                .orElseThrow(() -> new UnauthorizedException("Sessão expirada, faça login novamente"));

        TenantContext.set(user.getTenantId());

        stored.setRevokedAt(Instant.now());
        refreshTokenJpaRepository.save(stored);

        return issueTokens(user);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenJpaRepository.findByTokenHash(TokenHasher.sha256Hex(rawRefreshToken))
                .ifPresent(token -> {
                    TenantContext.set(token.getTenantId());
                    token.setRevokedAt(Instant.now());
                    refreshTokenJpaRepository.save(token);
                });
    }

    private AuthResult issueTokens(User user) {
        Set<Permission> permissions = RolePermissions.of(user.getRole());
        String accessToken = jwtTokenProvider.generateAccessToken(user, permissions);

        String rawRefreshToken = generateOpaqueToken();
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUserId(user.getId());
        refreshToken.setTenantId(user.getTenantId());
        refreshToken.setTokenHash(TokenHasher.sha256Hex(rawRefreshToken));
        refreshToken.setExpiresAt(Instant.now().plus(REFRESH_TOKEN_TTL));
        refreshTokenJpaRepository.save(refreshToken);

        AuthenticatedUserResponse userResponse = new AuthenticatedUserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole().name(),
                user.getTenantId(),
                permissions.stream().map(Enum::name).sorted().toList(),
                user.getCalendarToken());

        return new AuthResult(accessToken, rawRefreshToken, userResponse);
    }

    /** Etapas padrão de todo pipeline novo; o tenant pode renomear/reordenar/adicionar depois. */
    private void seedDefaultPipeline(UUID tenantId) {
        List<PipelineStage> defaults = List.of(
                newStage(tenantId, "Novo", 0, "#3b82f6", true, false, false),
                newStage(tenantId, "Em Atendimento", 1, "#8b5cf6", false, false, false),
                newStage(tenantId, "Visita Agendada", 2, "#f59e0b", false, false, false),
                newStage(tenantId, "Proposta", 3, "#ec4899", false, false, false),
                newStage(tenantId, "Ganho", 4, "#22c55e", false, true, false),
                newStage(tenantId, "Perdido", 5, "#ef4444", false, false, true));
        pipelineStageJpaRepository.saveAll(defaults);
    }

    private PipelineStage newStage(UUID tenantId, String name, int position, String color,
                                     boolean isDefault, boolean isWon, boolean isLost) {
        PipelineStage stage = new PipelineStage();
        stage.setTenantId(tenantId);
        stage.setName(name);
        stage.setPosition(position);
        stage.setColor(color);
        stage.setDefault(isDefault);
        stage.setWon(isWon);
        stage.setLost(isLost);
        return stage;
    }

    private String generateOpaqueToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String generateUniqueSlug(String name) {
        String base = Slugify.of(name);
        String slug = base;
        int attempt = 0;
        while (tenantJpaRepository.existsBySlug(slug)) {
            attempt++;
            slug = base + "-" + UUID.randomUUID().toString().substring(0, 4);
            if (attempt > 5) {
                throw new ConflictException("Não foi possível gerar um identificador único para a imobiliária");
            }
        }
        return slug;
    }
}
