package com.tabletennisbusiness.app.infrastructure.seed;

import com.tabletennisbusiness.app.domain.model.user.UserAccount;
import com.tabletennisbusiness.app.domain.model.user.UserId;
import com.tabletennisbusiness.app.domain.model.user.UserRole;
import com.tabletennisbusiness.app.domain.port.out.PasswordHasherPort;
import com.tabletennisbusiness.app.domain.port.out.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class UserDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(UserDataSeeder.class);

    private final UserAccountRepository userRepository;
    private final PasswordHasherPort passwordHasher;

    public UserDataSeeder(UserAccountRepository userRepository, PasswordHasherPort passwordHasher) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        Instant now = Instant.now();
        userRepository.save(new UserAccount(
                UserId.newId(), "admin", passwordHasher.hash("Admin123!"),
                "Administrateur", "Gestionnaire des rôles", Set.of(UserRole.USER, UserRole.ADMIN), now
        ));
        userRepository.save(new UserAccount(
                UserId.newId(), "reviewer", passwordHasher.hash("Reviewer123!"),
                "Coach Reviewer", "Entraîneur DEJEPS", Set.of(UserRole.USER, UserRole.REVIEWER), now
        ));
        userRepository.save(new UserAccount(
                UserId.newId(), "pro", passwordHasher.hash("Pro123!"),
                "Alex Pro", "Joueur N°120 FFTT", Set.of(UserRole.USER, UserRole.REVIEWER), now
        ));
        userRepository.save(new UserAccount(
                UserId.newId(), "user", passwordHasher.hash("User123!"),
                "Joueur Test", null, Set.of(UserRole.USER), now
        ));
        log.info("Seeded default test accounts: admin (ADMIN), reviewer (REVIEWER), pro (REVIEWER), user (USER).");
    }
}
