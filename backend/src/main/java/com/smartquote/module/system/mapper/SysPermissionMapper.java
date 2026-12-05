package com.smartquote.module.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 权限数据访问。
 */
@Mapper
public interface SysPermissionMapper {

    /**
     * 查询某个角色拥有的权限码。
     */
    @Select("""
            SELECT p.code
            FROM sys_permission p
            JOIN sys_role_permission rp ON rp.permission_id = p.id
            WHERE rp.role_code = #{roleCode}
            ORDER BY p.sort, p.id
            """)
    List<String> selectCodesByRole(@Param("roleCode") String roleCode);
}
