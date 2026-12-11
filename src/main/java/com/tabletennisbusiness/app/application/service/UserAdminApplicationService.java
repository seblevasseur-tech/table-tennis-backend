package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.exception.ForbiddenException;
import com.tabletennisbusiness.app.domain.exception.InvalidDomainValueException;
import com.tabletennisbusiness.app.domain.exception.ResourceNotFoundException;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.user.UserAccount;
import com.tabletennisbusiness.app.domain.model.user.UserId;
import com.tabletennisbusiness.app.domain.model.user.UserRole;
import com.tabletennisbusiness.app.domain.port.in.AuthUseCase;
import com.tabletennisbusiness.app.domain.port.in.UserAdminUseCase;
import com.tabletennisbusiness.app.domain.port.out.UserAccountRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.Set;

public class UserAdminApplicationService implements UserAdminUseCase {

    private final UserAccountRepository userRepository;

    public UserAdminApplicationService(UserAccountRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<AuthUseCase.UserProfileView> searchUsers(UserId adminActorId, String usernameFilter, int page, int size) {
        requireAdmin(adminActorId);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        PageResult<UserAccount> res = userRepository.searchByUsername(usernameFilter, safePage, safeSize);
        return new PageResult<>(
                res.items().stream().map(AuthUseCase.UserProfileView::from).toList(),
                res.page(),
                res.size(),
                res.totalElements(),
                res.totalPages()
        );
    }

    @Override
    @Transactional
    public AuthUseCase.UserProfileView updateUserRoles(UpdateRolesCommand command) {
        requireAdmin(command.adminActorId());
        UserAccount target = userRepository.findById(UserId.of(command.targetUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));

        Set<UserRole> nextRoles = EnumSet.of(UserRole.USER);
        if (command.roles() != null) {
            nextRoles.addAll(command.roles());
        }

        boolean removingAdmin = target.isAdmin() && !nextRoles.contains(UserRole.ADMIN);
        if (removingAdmin && userRepository.countByRole(UserRole.ADMIN) <= 1) {
            throw new InvalidDomainValueException("Impossible de retirer le droit ADMIN au dernier administrateur");
        }

        UserAccount updated = userRepository.save(new UserAccount(
                target.id(),
                target.username(),
                target.passwordHash(),
                target.displayName(),
                command.credentials() != null ? command.credentials() : target.credentials(),
                nextRoles,
                target.createdAt()
        ));
        return AuthUseCase.UserProfileView.from(updated);
    }

    private void requireAdmin(UserId actorId) {
        UserAccount actor = userRepository.findById(actorId)
                .orElseThrow(() -> new ForbiddenException("Accès administrateur requis"));
        if (!actor.isAdmin()) {
            throw new ForbiddenException("Le droit ADMIN est requis pour gérer les rôles utilisateurs");
        }
    }
}
