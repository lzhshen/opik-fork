package com.opik.enterprise.identity.south.port;

import com.opik.enterprise.identity.domain.user.User;
import java.util.Optional;

public interface UserRepository {

    Optional<User> findByAccount(String account);

    Optional<User> findBySession(String sessionId);

    void save(User user);
}
