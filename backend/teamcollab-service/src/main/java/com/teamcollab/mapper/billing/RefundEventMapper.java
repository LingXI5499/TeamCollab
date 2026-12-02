package com.teamcollab.mapper.billing;

import com.teamcollab.pojo.entity.RefundEventEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 退款事件时间线数据访问。只追加，不提供改删。
public interface RefundEventMapper {

    int insert(RefundEventEntity event);

    List<RefundEventEntity> selectByRefundNo(@Param("refundNo") String refundNo);
}
