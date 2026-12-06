package com.teamtask.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("dict_item")
public class DictItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long typeId;
    private String label;
    private String value;
    private Integer sort;
    private Integer status;
    private LocalDateTime createdAt;
}
