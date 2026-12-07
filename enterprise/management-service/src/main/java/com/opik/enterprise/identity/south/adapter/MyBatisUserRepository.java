package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.domain.user.EmployeeProfile;
import com.opik.enterprise.identity.domain.user.PlatformRole;
import com.opik.enterprise.identity.domain.user.Session;
import com.opik.enterprise.identity.domain.user.User;
import com.opik.enterprise.identity.domain.user.UserStatus;
import com.opik.enterprise.identity.south.port.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

@Repository
class MyBatisUserRepository implements UserRepository {

    private final UserMapper mapper;

    MyBatisUserRepository(UserMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<User> findByAccount(String account) {
        return mapper.findByAccount(account).map(this::toUser);
    }

    @Override
    public Optional<User> findBySessionId(String sessionId) {
        return mapper.findBySessionId(sessionId).map(this::toUser);
    }

    @Override
    public List<User> findEmployees() {
        return mapper.findEmployees().stream().map(this::toUser).toList();
    }

    @Override
    public void save(User user) {
        EmployeeProfile profile = user.profile();
        mapper.upsertUser(new UserMapper.UserRow(profile.account(), profile.displayName(), profile.department(),
                user.platformRole().name(), user.status().name(), user.builtIn(),
                user.lastLoginAt().orElse(null)));
        mapper.deleteSessions(user.account());
        user.sessions().forEach(session -> mapper.insertSession(session.id(), user.account(), session.expiresAt(),
                false));
        user.sessionsEndedByDeactivation().forEach(session -> mapper.insertSession(session.id(), user.account(),
                session.expiresAt(), true));
    }

    private User toUser(UserMapper.UserRow row) {
        Map<Boolean, List<Session>> sessions = mapper.findSessions(row.account()).stream()
                .collect(Collectors.partitioningBy(UserMapper.SessionRow::endedByDeactivation,
                        Collectors.mapping(session -> new Session(session.id(), session.expiresAt()),
                                Collectors.toList())));
        return User.of(new EmployeeProfile(row.account(), row.displayName(), row.department()),
                PlatformRole.valueOf(row.platformRole()), UserStatus.valueOf(row.status()), row.builtIn(),
                sessions.get(false), sessions.get(true), row.lastLoginAt());
    }

    @Override
    public int countOtherActiveEmployeePlatformAdmins(String account) {
        return mapper.countOtherActiveEmployeePlatformAdmins(account);
    }

    @Override
    public int countOtherActivePlatformAdmins(String account) {
        return mapper.countOtherActivePlatformAdmins(account);
    }

    @Override
    public int countEmployees() {
        return mapper.countEmployees();
    }

    @Override
    public int countEmployeesSignedInSince(Instant since) {
        return mapper.countEmployeesSignedInSince(since);
    }
}
