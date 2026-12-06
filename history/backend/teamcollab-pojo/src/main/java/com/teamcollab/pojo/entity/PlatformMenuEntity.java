package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 平台菜单：只控制导航，接口仍按权限码校验
@Data
@TableName("platform_menu")
public class PlatformMenuEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String menuCode;

    private Long parentId;

    private String menuName;

    private String routePath;

    private String permCode;

    private Integer sortNo;

    private Integer visible;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer isDeleted;
}
