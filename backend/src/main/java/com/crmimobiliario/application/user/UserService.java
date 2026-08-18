package com.crmimobiliario.application.user;

import com.crmimobiliario.domain.user.Role;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.TokenGenerator;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ConflictException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserJpaRepository userJpaRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    @Transactional(readOnly = true)
    public List<UserResponse> listUsers(AuthenticatedUser actor) {
        return userJpaRepository.findAllByTenantId(actor.tenantId()).stream()
                .map(userMapper::toResponse)
                .toList();
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest request, AuthenticatedUser actor) {
        if (request.role() == Role.PLATFORM_ADMIN) {
            throw new BusinessException("Não é possível criar um administrador da plataforma por aqui");
        }
        if (userJpaRepository.existsByEmail(request.email())) {
            throw new ConflictException("Já existe uma conta com este e-mail");
        }

        User user = new User();
        user.setTenantId(actor.tenantId());
        user.setName(request.name());
        user.setEmail(request.email());
        user.setPasswordHash(passwordEncoder.encode(request.initialPassword()));
        user.setRole(request.role());
        user.setCity(request.city());
        user.setCalendarToken(TokenGenerator.generate());

        return userMapper.toResponse(userJpaRepository.save(user));
    }

    @Transactional
    public UserResponse updateUser(UUID id, UpdateUserRequest request, AuthenticatedUser actor) {
        if (request.role() == Role.PLATFORM_ADMIN) {
            throw new BusinessException("Não é possível promover um usuário a administrador da plataforma");
        }
        User user = findOwnedUser(id, actor);
        user.setName(request.name());
        user.setRole(request.role());
        user.setStatus(request.status());
        user.setCity(request.city());
        if (request.availableForDistribution() != null) {
            user.setAvailableForDistribution(request.availableForDistribution());
        }

        return userMapper.toResponse(userJpaRepository.save(user));
    }

    @Transactional
    public void deleteUser(UUID id, AuthenticatedUser actor) {
        if (id.equals(actor.userId())) {
            throw new BusinessException("Você não pode excluir seu próprio usuário");
        }
        User user = findOwnedUser(id, actor);
        userJpaRepository.delete(user);
    }

    private User findOwnedUser(UUID id, AuthenticatedUser actor) {
        return userJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
    }
}
