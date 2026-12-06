package com.teamtask.pojo.dto;

import com.teamtask.common.enums.TenantStatus;
import lombok.Data;

@Data
public class TenantUpdateRequest {
    private String name;
    private String contactName;
    private TenantStatus status;
    private Integer seatLimit;
    private Integer projectLimit;
    private String remark;
}
