package com.teamcollab.mapper.billing;

import com.teamcollab.pojo.entity.OrderEventEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 订单事件时间线数据访问。SQL 见 resources/mapper/billing/OrderEventMapper.xml。
// 只提供 insert 与查询，刻意不提供 update/delete：时间线被改过就失去排障价值。
public interface OrderEventMapper {

    int insert(OrderEventEntity event);

    List<OrderEventEntity> selectByOrderNo(@Param("orderNo") String orderNo);
}
