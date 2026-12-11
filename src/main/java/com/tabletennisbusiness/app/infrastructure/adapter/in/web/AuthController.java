package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

import com.tabletennisbusiness.app.domain.model.user.UserAccount;
import com.tabletennisbusiness.app.domain.port.in.AuthUseCase;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthUseCase authUseCase;
    private final AuthRequestContext authContext;

    public AuthController(AuthUseCase authUseCase, AuthRequestContext authContext) {
        this.authUseCase = authUseCase;
        this.authContext = authContext;
    }

    public record RegisterRequest(String username, String password, String displayName) {}
    public record LoginRequest(String username, String password) {}

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthUseCase.AuthResult register(@RequestBody RegisterRequest req) {
        return authUseCase.register(new AuthUseCase.RegisterCommand(req.username(), req.password(), req.displayName()));
    }

    @PostMapping("/login")
    public AuthUseCase.AuthResult login(@RequestBody LoginRequest req) {
        return authUseCase.login(new AuthUseCase.LoginCommand(req.username(), req.password()));
    }

    @GetMapping("/me")
    public AuthUseCase.UserProfileView me(HttpServletRequest request) {
        UserAccount user = authContext.requireAuthenticated(request);
        return authUseCase.getCurrentUser(user.id());
    }
}
