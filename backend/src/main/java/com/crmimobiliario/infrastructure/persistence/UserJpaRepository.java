package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.user.Role;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.domain.user.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserJpaRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findAllByTenantId(UUID tenantId);

    Optional<User> findByIdAndTenantId(UUID id, UUID tenantId);

    List<User> findAllByTenantIdAndRoleAndStatus(UUID tenantId, Role role, UserStatus status);

    long countByTenantIdAndRoleAndStatusAndAvailableForDistribution(UUID tenantId, Role role, UserStatus status, boolean availableForDistribution);

    Optional<User> findByCalendarToken(String calendarToken);
}
