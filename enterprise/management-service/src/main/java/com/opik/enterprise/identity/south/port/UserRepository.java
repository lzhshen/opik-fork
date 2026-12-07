package com.opik.enterprise.identity.south.port;

import com.opik.enterprise.identity.domain.user.User;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Where users and their sessions are kept. */
public interface UserRepository {

    Optional<User> findByAccount(String account);

    /** The user who owns the session stored under this id. */
    Optional<User> findBySessionId(String sessionId);

    /** Every enrolled employee (the built-in admin account left out), in the order they first signed in. */
    List<User> findEmployees();

    void save(User user);

    /** Active employee platform admins other than {@code account}; the built-in admin is never one of them. */
    int countOtherActivePlatformAdmins(String account);

    /** How many employees are enrolled; the built-in admin account is not one. */
    int countEmployees();

    /** How many enrolled employees last signed in at or after {@code since}; the built-in admin is not one. */
    int countEmployeesSignedInSince(Instant since);

    /**
     * How many active employee platform admins there are besides {@code account}; the built-in admin is not one. They
     * stay locked until the transaction ends, so concurrent deactivations cannot leave the platform without one.
     */
    int countOtherActiveEmployeePlatformAdmins(String account);
}
