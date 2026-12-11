package com.tabletennisbusiness.app.domain.port.out;

import com.tabletennisbusiness.app.domain.model.user.UserAccount;
import com.tabletennisbusiness.app.domain.model.user.UserId;

import java.util.Optional;

public interface AuthTokenPort {
    String issueToken(UserAccount account);
    Optional<UserId> verifyAndExtractUserId(String token);
}
