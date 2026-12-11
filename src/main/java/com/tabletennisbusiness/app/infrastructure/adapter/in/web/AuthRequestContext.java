package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

import com.tabletennisbusiness.app.domain.exception.ForbiddenException;
import com.tabletennisbusiness.app.domain.exception.UnauthorizedException;
import com.tabletennisbusiness.app.domain.model.user.UserAccount;
import com.tabletennisbusiness.app.domain.model.user.UserId;
import com.tabletennisbusiness.app.domain.model.user.UserRole;
import com.tabletennisbusiness.app.domain.port.out.AuthTokenPort;
import com.tabletennisbusiness.app.domain.port.out.UserAccountRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class AuthRequestContext {

    private final AuthTokenPort tokenPort;
    private final UserAccountRepository userRepository;

    public AuthRequestContext(AuthTokenPort tokenPort, UserAccountRepository userRepository) {
        this.tokenPort = tokenPort;
        this.userRepository = userRepository;
    }

    public Optional<UserAccount> resolveOptional(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            return Optional.empty();
        }
        String token = header.substring("Bearer ".length()).trim();
        Optional<UserId> userId = tokenPort.verifyAndExtractUserId(token);
        return userId.flatMap(userRepository::findById);
    }

    public UserAccount requireAuthenticated(HttpServletRequest request) {
        return resolveOptional(request)
                .orElseThrow(() -> new UnauthorizedException("Connexion requise pour cette action"));
    }

    public UserAccount requireRole(HttpServletRequest request, UserRole role) {
        UserAccount user = requireAuthenticated(request);
        if (!user.hasRole(role)) {
            throw new ForbiddenException("Le droit " + role.name() + " est requis pour cette action");
        }
        return user;
    }
}
