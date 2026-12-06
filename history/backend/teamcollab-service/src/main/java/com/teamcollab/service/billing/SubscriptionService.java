package com.teamcollab.service.billing;

import com.teamcollab.pojo.entity.SubscriptionOrderEntity;
import com.teamcollab.vo.SubscriptionVO;

// 订阅权益服务。
// 权益的唯一口径是 tenant_subscription 最新 ACTIVE 快照，不是订单状态——
// 订单是钱的流水，快照才是"客户现在能用什么"。
public interface SubscriptionService {

    // 当前权益；没有有效订阅时返回 null（前端显示"未订阅"）
    SubscriptionVO current(Long tenantId);

    // 已付费到哪一天：续费从最远一期往后接，不受未来续费单影响
    java.time.LocalDate paidThrough(Long tenantId);

    // 权益变更历史（新→旧），客服排障看"什么时候变成这个套餐的"
    java.util.List<SubscriptionVO> history(Long tenantId, int limit);

    // 支付成功后授予权益：新建一条 ACTIVE 快照，旧快照置 SUPERSEDED
    void grantForOrder(SubscriptionOrderEntity order);

    // 退款成功后回收权益：撤销当前快照，必要时恢复上一份仍在有效期内的快照
    void revokeForRefund(String orderNo, Long tenantId);
}
