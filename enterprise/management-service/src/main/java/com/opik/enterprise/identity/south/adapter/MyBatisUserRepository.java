package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.domain.user.Session;
import com.opik.enterprise.identity.domain.user.User;
import com.opik.enterprise.identity.south.adapter.UserMapper.SessionRow;
import com.opik.enterprise.identity.south.adapter.UserMapper.UserRow;
import com.opik.enterprise.identity.south.port.UserRepository;
import java.time.Instant;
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
        return Optional.ofNullable(mapper.findUser(account)).map(this::toUser);
    }

    @Override
    public Optional<User> findBySession(String sessionId) {
        return Optional.ofNullable(mapper.findAccountBySession(sessionId)).flatMap(this::findByAccount);
    }

    @Override
    public void save(User user) {
        mapper.upsertUser(new UserRow(user.account(), user.name(), user.department(), user.platformRole(),
                user.status(), user.builtIn()));
        mapper.deleteSessions(user.account());
        user.sessions().forEach(session -> mapper.insertSession(user.account(),
                new SessionRow(session.id(), session.expiresAt().toEpochMilli())));
    }

    private User toUser(UserRow row) {
        return User.restore(row.account(), row.name(), row.department(), row.platformRole(), row.status(),
                row.builtIn(),
                mapper.findSessions(row.account()).stream()
                        .map(session -> new Session(session.sessionId(), Instant.ofEpochMilli(session.expiresAt())))
                        .toList());
    }
}
