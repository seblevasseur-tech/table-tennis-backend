package com.tabletennisbusiness.app.infrastructure.adapter.out.persistence;

import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.user.UserAccount;
import com.tabletennisbusiness.app.domain.model.user.UserId;
import com.tabletennisbusiness.app.domain.model.user.UserRole;
import com.tabletennisbusiness.app.domain.port.out.UserAccountRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class UserAccountPersistenceAdapter implements UserAccountRepository {

    private final SpringDataUserAccountRepository jpaRepo;

    public UserAccountPersistenceAdapter(SpringDataUserAccountRepository jpaRepo) {
        this.jpaRepo = jpaRepo;
    }

    @Override
    public UserAccount save(UserAccount account) {
        return toDomain(jpaRepo.save(toEntity(account)));
    }

    @Override
    public Optional<UserAccount> findById(UserId id) {
        return jpaRepo.findById(id.value()).map(this::toDomain);
    }

    @Override
    public Optional<UserAccount> findByUsername(String username) {
        return jpaRepo.findByUsernameIgnoreCase(username).map(this::toDomain);
    }

    @Override
    public boolean existsByUsername(String username) {
        return jpaRepo.existsByUsernameIgnoreCase(username);
    }

    @Override
    public PageResult<UserAccount> searchByUsername(String usernameFilter, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("username").ascending());
        Page<UserAccountJpaEntity> result = (usernameFilter == null || usernameFilter.isBlank())
                ? jpaRepo.findAll(pageable)
                : jpaRepo.findByUsernameContainingIgnoreCase(usernameFilter.trim(), pageable);
        return new PageResult<>(
                result.getContent().stream().map(this::toDomain).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Override
    public long countByRole(UserRole role) {
        return jpaRepo.countByRolesCsvContaining(role.name());
    }

    @Override
    public long count() {
        return jpaRepo.count();
    }

    private UserAccountJpaEntity toEntity(UserAccount a) {
        UserAccountJpaEntity e = new UserAccountJpaEntity();
        e.setId(a.id().value());
        e.setUsername(a.username());
        e.setPasswordHash(a.passwordHash());
        e.setDisplayName(a.displayName());
        e.setCredentials(a.credentials());
        e.setRolesCsv(a.roles().stream().map(Enum::name).sorted().collect(Collectors.joining(",")));
        e.setCreatedAt(a.createdAt());
        return e;
    }

    private UserAccount toDomain(UserAccountJpaEntity e) {
        Set<UserRole> roles = EnumSet.of(UserRole.USER);
        if (e.getRolesCsv() != null && !e.getRolesCsv().isBlank()) {
            Arrays.stream(e.getRolesCsv().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .forEach(token -> {
                        try { roles.add(UserRole.valueOf(token)); } catch (IllegalArgumentException ignored) {}
                    });
        }
        return new UserAccount(
                UserId.of(e.getId()),
                e.getUsername(),
                e.getPasswordHash(),
                e.getDisplayName(),
                e.getCredentials(),
                roles,
                e.getCreatedAt()
        );
    }
}
