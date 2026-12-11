package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.exception.DuplicateEquipmentException;
import com.tabletennisbusiness.app.domain.exception.InvalidDomainValueException;
import com.tabletennisbusiness.app.domain.exception.UnauthorizedException;
import com.tabletennisbusiness.app.domain.model.user.UserAccount;
import com.tabletennisbusiness.app.domain.model.user.UserId;
import com.tabletennisbusiness.app.domain.model.user.UserRole;
import com.tabletennisbusiness.app.domain.port.in.AuthUseCase;
import com.tabletennisbusiness.app.domain.port.out.AuthTokenPort;
import com.tabletennisbusiness.app.domain.port.out.PasswordHasherPort;
import com.tabletennisbusiness.app.domain.port.out.UserAccountRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;

public class AuthApplicationService implements AuthUseCase {

    private final UserAccountRepository userRepository;
    private final PasswordHasherPort passwordHasher;
    private final AuthTokenPort tokenPort;

    public AuthApplicationService(
            UserAccountRepository userRepository,
            PasswordHasherPort passwordHasher,
            AuthTokenPort tokenPort
    ) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.tokenPort = tokenPort;
    }

    @Override
    @Transactional
    public AuthResult register(RegisterCommand command) {
        if (command.username() == null || command.username().isBlank()) {
            throw new InvalidDomainValueException("Identifiant obligatoire");
        }
        if (command.password() == null || command.password().length() < 6) {
            throw new InvalidDomainValueException("Le mot de passe doit contenir au moins 6 caractères");
        }
        String normalized = command.username().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsername(normalized)) {
            throw new DuplicateEquipmentException("Cet identifiant est déjà utilisé : " + normalized);
        }

        UserAccount created = userRepository.save(new UserAccount(
                UserId.newId(),
                normalized,
                passwordHasher.hash(command.password()),
                command.displayName(),
                null,
                Set.of(UserRole.USER),
                Instant.now()
        ));

        return new AuthResult(tokenPort.issueToken(created), UserProfileView.from(created));
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResult login(LoginCommand command) {
        if (command.username() == null || command.password() == null) {
            throw new UnauthorizedException("Identifiant ou mot de passe incorrect");
        }
        String normalized = command.username().trim().toLowerCase(Locale.ROOT);
        UserAccount account = userRepository.findByUsername(normalized)
                .orElseThrow(() -> new UnauthorizedException("Identifiant ou mot de passe incorrect"));

        if (!passwordHasher.matches(command.password(), account.passwordHash())) {
            throw new UnauthorizedException("Identifiant ou mot de passe incorrect");
        }
        return new AuthResult(tokenPort.issueToken(account), UserProfileView.from(account));
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileView getCurrentUser(UserId userId) {
        UserAccount account = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Session invalide"));
        return UserProfileView.from(account);
    }
}
