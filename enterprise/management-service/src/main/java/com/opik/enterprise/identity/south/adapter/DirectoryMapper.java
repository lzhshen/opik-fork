package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.south.port.EmployeeProfile;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
interface DirectoryMapper {

    /** {@code pattern} is a LIKE pattern with {@code !} as the escape character. */
    @Select("SELECT account, name, department FROM identity_directory_employee"
            + " WHERE name LIKE #{pattern} ESCAPE '!' OR account LIKE #{pattern} ESCAPE '!'"
            + " OR department LIKE #{pattern} ESCAPE '!'"
            + " ORDER BY account LIMIT #{limit}")
    List<EmployeeProfile> search(String pattern, int limit);

    @Insert("INSERT INTO identity_directory_employee (account, name, department)"
            + " VALUES (#{account}, #{name}, #{department})"
            + " ON DUPLICATE KEY UPDATE name = VALUES(name), department = VALUES(department)")
    void upsert(EmployeeProfile employee);
}
