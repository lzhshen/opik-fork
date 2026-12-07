package com.opik.enterprise.identity.south.adapter;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
interface UserMapper {

    @Select("SELECT account, display_name, department, platform_role, status, built_in, last_login_at"
            + " FROM identity_user"
            + " WHERE account = #{account}")
    Optional<UserRow> findByAccount(@Param("account") String account);

    @Select("SELECT u.account, u.display_name, u.department, u.platform_role, u.status, u.built_in,"
            + " u.last_login_at"
            + " FROM identity_user u"
            + " JOIN identity_session s ON s.account = u.account WHERE s.id = #{sessionId}")
    Optional<UserRow> findBySessionId(@Param("sessionId") String sessionId);

    @Select("SELECT account, display_name, department, platform_role, status, built_in, last_login_at"
            + " FROM identity_user WHERE built_in = FALSE ORDER BY created_at, account")
    List<UserRow> findEmployees();

    @Select("SELECT id, expires_at, ended_by_deactivation FROM identity_session WHERE account = #{account}")
    List<SessionRow> findSessions(@Param("account") String account);

    @Insert("INSERT INTO identity_user (account, display_name, department, platform_role, status, built_in,"
            + " last_login_at, created_at) VALUES (#{account}, #{displayName}, #{department}, #{platformRole},"
            + " #{status}, #{builtIn}, #{lastLoginAt}, NOW(3))"
            + " ON DUPLICATE KEY UPDATE display_name = VALUES(display_name), department = VALUES(department),"
            + " platform_role = VALUES(platform_role), status = VALUES(status),"
            + " last_login_at = VALUES(last_login_at)")
    void upsertUser(UserRow user);

    @Select("SELECT COUNT(*) FROM identity_user WHERE built_in = FALSE")
    int countEmployees();

    @Select("SELECT COUNT(*) FROM identity_user WHERE built_in = FALSE AND status = 'ACTIVE'"
            + " AND platform_role = 'PLATFORM_ADMIN' AND account <> #{account}")
    int countOtherActivePlatformAdmins(@Param("account") String account);

    @Select("SELECT COUNT(*) FROM identity_user WHERE built_in = FALSE AND last_login_at >= #{since}")
    int countEmployeesSignedInSince(@Param("since") Instant since);

    @Delete("DELETE FROM identity_session WHERE account = #{account}")
    void deleteSessions(@Param("account") String account);

    @Insert("INSERT INTO identity_session (id, account, expires_at, ended_by_deactivation)"
            + " VALUES (#{id}, #{account}, #{expiresAt}, #{endedByDeactivation})")
    void insertSession(@Param("id") String id, @Param("account") String account,
            @Param("expiresAt") Instant expiresAt, @Param("endedByDeactivation") boolean endedByDeactivation);

    /** Locks the counted rows until the transaction ends, so two admins cannot deactivate each other at once. */
    @Select("SELECT COUNT(*) FROM identity_user WHERE built_in = FALSE AND platform_role = 'PLATFORM_ADMIN'"
            + " AND status = 'ACTIVE' AND account <> #{account} FOR UPDATE")
    int countOtherActiveEmployeePlatformAdmins(@Param("account") String account);

    record UserRow(String account, String displayName, String department, String platformRole, String status,
            boolean builtIn, Instant lastLoginAt) {
    }

    record SessionRow(String id, Instant expiresAt, boolean endedByDeactivation) {
    }
}
