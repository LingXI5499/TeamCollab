package com.teamcollab.vo;

import lombok.Data;

import java.util.List;

// 项目成员 + 项目角色
@Data
public class ProjectMemberVO {

    private Long memberId;
    private String userName;
    private String email;
    private String dept;
    private String joinStatus;
    private List<String> roles;
    private List<String> roleNames;
}
