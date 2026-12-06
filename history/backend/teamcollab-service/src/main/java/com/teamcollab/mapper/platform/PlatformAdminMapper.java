package com.teamcollab.mapper.platform;

import com.teamcollab.pojo.entity.PlatformAdminEntity;
import com.teamcollab.pojo.vo.PlatformAdminVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 平台账号管理：账号 CRUD、角色绑定与超管转让
@Mapper
public interface PlatformAdminMapper {

    List<PlatformAdminVO> selectAdmins();

    PlatformAdminEntity selectAdminById(@Param("id") Long id);

    PlatformAdminEntity selectAdminByUsername(@Param("username") String username);

    int insertAdmin(PlatformAdminEntity entity);

    int updateAdmin(PlatformAdminEntity entity);

    int updateAdminStatus(@Param("id") Long id, @Param("status") Integer status);

    List<String> selectRoleCodesByAdmin(@Param("adminId") Long adminId);

    List<String> selectRoleNamesByAdmin(@Param("adminId") Long adminId);

    int deleteAdminRoles(@Param("adminId") Long adminId);

    int insertAdminRole(@Param("adminId") Long adminId, @Param("roleId") Long roleId,
                        @Param("roleCode") String roleCode);

    int countSuperAdminRoleByAdmin(@Param("adminId") Long adminId);

    int deleteSuperAdminRole();
}
