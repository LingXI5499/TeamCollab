package com.teamcollab.mapper.tenant;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.TenantMemberEntity;
import com.teamcollab.vo.TeamMemberVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

// 团队成员数据访问
public interface TenantMemberMapper extends BaseMapper<TenantMemberEntity> {

    // 成员列表：团队身份 + 项目数
    List<TeamMemberVO> selectMemberList(@Param("keyword") String keyword);

    // 成员的项目角色汇总，供列表一次性填充
    List<Map<String, Object>> selectMemberProjectRoles(@Param("memberIds") List<Long> memberIds);

    // 接受邀请时按全局用户查成员，判断是否已在团队里
    TenantMemberEntity selectByUserId(@Param("userId") Long userId);
}
