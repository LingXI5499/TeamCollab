package com.teamcollab.pojo.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

// 我加入的团队摘要；memberId/teamRole 只给服务端内部用，不下发
@Data
public class TeamBriefVO {

    private Long tenantId;

    private String name;

    private String planCode;

    @JsonIgnore
    private Long memberId;

    @JsonIgnore
    private String teamRole;
}
