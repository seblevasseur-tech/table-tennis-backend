package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.user.UserAccount;
import com.tabletennisbusiness.app.domain.model.user.UserRole;
import com.tabletennisbusiness.app.domain.port.in.AuthUseCase;
import com.tabletennisbusiness.app.domain.port.in.UserAdminUseCase;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/users")
public class UserAdminController {

    private final UserAdminUseCase userAdminUseCase;
    private final AuthRequestContext authContext;

    public UserAdminController(UserAdminUseCase userAdminUseCase, AuthRequestContext authContext) {
        this.userAdminUseCase = userAdminUseCase;
        this.authContext = authContext;
    }

    public record UpdateRolesRequest(Set<UserRole> roles, String credentials) {}

    @GetMapping
    public PageResult<AuthUseCase.UserProfileView> searchUsers(
            HttpServletRequest request,
            @RequestParam(required = false) String username,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        UserAccount admin = authContext.requireRole(request, UserRole.ADMIN);
        return userAdminUseCase.searchUsers(admin.id(), username, page, size);
    }

    @PutMapping("/{id}/roles")
    public AuthUseCase.UserProfileView updateRoles(
            HttpServletRequest request,
            @PathVariable UUID id,
            @RequestBody UpdateRolesRequest body
    ) {
        UserAccount admin = authContext.requireRole(request, UserRole.ADMIN);
        return userAdminUseCase.updateUserRoles(
                new UserAdminUseCase.UpdateRolesCommand(admin.id(), id, body.roles(), body.credentials())
        );
    }
}
