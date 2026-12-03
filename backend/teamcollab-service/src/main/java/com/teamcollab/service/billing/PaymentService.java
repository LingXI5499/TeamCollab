package com.teamcollab.service.billing;

import com.teamcollab.dto.PaymentNotifyDTO;
import com.teamcollab.vo.PaymentNotifyResultVO;

// 支付服务：只处理"渠道告诉我钱到了"这一件事。
// 三个不可省的步骤：验签 → 幂等 → 金额核对，任何一步不过都不记账。
public interface PaymentService {

    // 处理渠道回调。返回给渠道的 success 决定它是否重推。
    PaymentNotifyResultVO handleNotify(PaymentNotifyDTO dto);

    // 0 元单内部结算：与回调共用同一套授予逻辑，避免两条路径算出两种权益
    void settleFreeOrder(String orderNo);

    // MVP 演示支付：没有真实渠道，BOSS 点击支付后按 MOCK 渠道结算
    void mockPay(String orderNo);
}
