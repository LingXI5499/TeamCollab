package com.teamcollab.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

// 团队成员可编辑资料：姓名、手机号、部门；邮箱与登录账号绑定，不允许在此修改
@Data
public class TeamMemberUpdateDTO {

    @Size(max = 64, message = "姓名不能超过 64 字")
    private String userName;

    @Size(max = 32, message = "手机号不能超过 32 字")
    private String phone;

    @Size(max = 64, message = "部门不能超过 64 字")
    private String dept;
}
