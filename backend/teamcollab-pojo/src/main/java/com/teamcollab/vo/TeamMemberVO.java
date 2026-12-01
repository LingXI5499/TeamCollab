package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

// 团队成员列表项：团队身份 + 项目角色摘要
@Data
public class TeamMemberVO {

    private Long id;
    private Long userId;
    private String userName;
    private String email;
    private String phone;
    private String dept;
    private String teamRole;
    private String seatStatus;
    private LocalDateTime joinedAt;
    private List<String> roles;
    private Integer projectCount;
}
