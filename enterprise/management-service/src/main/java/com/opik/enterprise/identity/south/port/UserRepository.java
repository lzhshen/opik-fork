package com.opik.enterprise.identity.south.port;

import com.opik.enterprise.identity.domain.user.User;
import java.util.Optional;

/** Where users and their sessions are kept. */
public interface UserRepository {

    Optional<User> findByAccount(String account);

    /** The user who owns the session stored under this id. */
    Optional<User> findBySessionId(String sessionId);

    void save(User user);
}
