package com.likecommunity.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.likecommunity.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface SysRoleMapper extends BaseMapper<SysRole> {

    @Select("SELECT r.role_code FROM sys_role r JOIN sys_user_role ur ON r.id=ur.role_id WHERE ur.user_id=#{userId}")
    List<String> findRoleCodesByUserId(@Param("userId") Long userId);

    @Select("SELECT DISTINCT m.permission_code FROM sys_menu m " +
            "JOIN sys_role_menu rm ON m.id=rm.menu_id " +
            "JOIN sys_user_role ur ON rm.role_id=ur.role_id " +
            "WHERE ur.user_id=#{userId} AND m.permission_code IS NOT NULL")
    List<String> findPermissionsByUserId(@Param("userId") Long userId);
}
