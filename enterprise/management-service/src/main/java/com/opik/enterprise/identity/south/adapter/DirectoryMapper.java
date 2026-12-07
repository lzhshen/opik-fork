package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.south.port.EmployeeProfile;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
interface DirectoryMapper {

    /** {@code pattern} is a LIKE pattern with {@code !} as the escape character. */
    @Select("SELECT account, name, department FROM identity_directory_employee"
            + " WHERE name LIKE #{pattern} ESCAPE '!' OR account LIKE #{pattern} ESCAPE '!'"
            + " OR department LIKE #{pattern} ESCAPE '!'"
            + " ORDER BY account LIMIT #{limit}")
    List<EmployeeProfile> search(String pattern, int limit);

    /** {@code accounts} must not be empty. */
    @Select("<script>SELECT account, name, department FROM identity_directory_employee WHERE account IN"
            + " <foreach item='account' collection='accounts' open='(' separator=',' close=')'>#{account}</foreach>"
            + "</script>")
    List<EmployeeProfile> findByAccounts(@Param("accounts") Collection<String> accounts);

    @Insert("INSERT INTO identity_directory_employee (account, name, department)"
            + " VALUES (#{account}, #{name}, #{department})"
            + " ON DUPLICATE KEY UPDATE name = VALUES(name), department = VALUES(department)")
    void upsert(EmployeeProfile employee);
}
