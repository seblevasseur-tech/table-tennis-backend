package com.tabletennisbusiness.app.domain.port.in;

import com.tabletennisbusiness.app.domain.model.user.UserAccount;
import com.tabletennisbusiness.app.domain.model.user.UserId;
import com.tabletennisbusiness.app.domain.model.user.UserRole;

import java.util.Set;
import java.util.UUID;

public interface AuthUseCase {

    AuthResult register(RegisterCommand command);

    AuthResult login(LoginCommand command);

    UserProfileView getCurrentUser(UserId userId);

    record RegisterCommand(String username, String password, String displayName) {}

    record LoginCommand(String username, String password) {}

    record UserProfileView(
            UUID id,
            String username,
            String displayName,
            String credentials,
            Set<UserRole> roles
    ) {
        public static UserProfileView from(UserAccount a) {
            return new UserProfileView(a.id().value(), a.username(), a.displayName(), a.credentials(), a.roles());
        }
    }

    record AuthResult(String token, UserProfileView user) {}
}
