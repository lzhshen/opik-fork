package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.domain.user.PlatformRole;
import com.opik.enterprise.identity.domain.user.UserStatus;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
interface UserMapper {

    @Select("SELECT account, name, department, platform_role, status, built_in FROM identity_user"
            + " WHERE account = #{account}")
    UserRow findUser(String account);

    @Select("SELECT account FROM identity_session WHERE session_id = #{sessionId}")
    String findAccountBySession(String sessionId);

    @Select("SELECT session_id, expires_at FROM identity_session WHERE account = #{account}")
    List<SessionRow> findSessions(String account);

    @Insert("INSERT INTO identity_user (account, name, department, platform_role, status, built_in)"
            + " VALUES (#{account}, #{name}, #{department}, #{platformRole}, #{status}, #{builtIn})"
            + " ON DUPLICATE KEY UPDATE name = VALUES(name), department = VALUES(department),"
            + " platform_role = VALUES(platform_role), status = VALUES(status)")
    void upsertUser(UserRow user);

    @Delete("DELETE FROM identity_session WHERE account = #{account}")
    void deleteSessions(String account);

    @Insert("INSERT INTO identity_session (session_id, account, expires_at)"
            + " VALUES (#{session.sessionId}, #{account}, #{session.expiresAt})")
    void insertSession(@Param("account") String account, @Param("session") SessionRow session);

    record UserRow(String account, String name, String department, PlatformRole platformRole, UserStatus status,
            boolean builtIn) {
    }

    record SessionRow(String sessionId, long expiresAt) {
    }
}
