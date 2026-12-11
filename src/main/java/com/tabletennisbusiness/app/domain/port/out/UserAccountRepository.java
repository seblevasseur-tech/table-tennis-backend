package com.tabletennisbusiness.app.domain.port.out;

import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.user.UserAccount;
import com.tabletennisbusiness.app.domain.model.user.UserId;
import com.tabletennisbusiness.app.domain.model.user.UserRole;

import java.util.Optional;

public interface UserAccountRepository {

    UserAccount save(UserAccount account);

    Optional<UserAccount> findById(UserId id);

    Optional<UserAccount> findByUsername(String username);

    boolean existsByUsername(String username);

    PageResult<UserAccount> searchByUsername(String usernameFilter, int page, int size);

    long countByRole(UserRole role);

    long count();
}
