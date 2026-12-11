package com.tabletennisbusiness.app.domain.port.in;

import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.user.UserId;
import com.tabletennisbusiness.app.domain.model.user.UserRole;

import java.util.Set;
import java.util.UUID;

public interface UserAdminUseCase {

    PageResult<AuthUseCase.UserProfileView> searchUsers(UserId adminActorId, String usernameFilter, int page, int size);

    AuthUseCase.UserProfileView updateUserRoles(UpdateRolesCommand command);

    record UpdateRolesCommand(
            UserId adminActorId,
            UUID targetUserId,
            Set<UserRole> roles,
            String credentials
    ) {}
}
