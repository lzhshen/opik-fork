package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.domain.user.EmployeeProfile;
import com.opik.enterprise.identity.domain.user.PlatformRole;
import com.opik.enterprise.identity.domain.user.Session;
import com.opik.enterprise.identity.domain.user.User;
import com.opik.enterprise.identity.domain.user.UserStatus;
import com.opik.enterprise.identity.south.port.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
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
        user.sessions().forEach(session -> mapper.insertSession(session.id(), user.account(), session.expiresAt()));
    }

    private User toUser(UserMapper.UserRow row) {
        return User.of(new EmployeeProfile(row.account(), row.displayName(), row.department()),
                PlatformRole.valueOf(row.platformRole()), UserStatus.valueOf(row.status()), row.builtIn(),
                mapper.findSessions(row.account()).stream()
                        .map(session -> new Session(session.id(), session.expiresAt()))
                        .toList(),
                row.lastLoginAt());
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
