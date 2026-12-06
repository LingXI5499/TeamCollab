package com.teamcollab.billing;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.TenantContext;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.InvoiceIssueDTO;
import com.teamcollab.dto.OrderCreateDTO;
import com.teamcollab.dto.PaymentNotifyDTO;
import com.teamcollab.dto.RefundApplyDTO;
import com.teamcollab.dto.RefundApproveDTO;
import com.teamcollab.dto.RefundReviewDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.billing.RefundOrderMapper;
import com.teamcollab.mapper.billing.SubscriptionOrderMapper;
import com.teamcollab.service.billing.DunningService;
import com.teamcollab.service.billing.InvoiceService;
import com.teamcollab.service.billing.OrderService;
import com.teamcollab.service.billing.PaymentService;
import com.teamcollab.service.billing.RefundService;
import com.teamcollab.service.billing.SubscriptionService;
import com.teamcollab.vo.OrderVO;
import com.teamcollab.vo.PaymentNotifyResultVO;
import com.teamcollab.vo.RefundVO;
import com.teamcollab.vo.SubscriptionVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// 付款链路的集成测试：跑真实 MySQL，覆盖 docs/dev-plan/line3-billing-collab.md §2.1/§2.2 的验收点。
//
// 为什么叫 *IT 而不是 *Test：它依赖本地数据库，不能让没有环境的 CI 直接红。
// 运行方式（需先建库并导入 01-schema.sql / 03-seed.sql）：
//   mvn -pl teamcollab-service test -Dtest=BillingMoneyPathIT -DDB_PASSWORD=你的密码
//
// 覆盖的正反用例：
//   1) 下单金额服务端重算，四条金额线闭合
//   2) 支付回调重复推送不重复记账、不重复授予权益
//   3) 同一订单第二笔在途退款被拒
//   4) 初审人 = 终审人被拒
//   5) 退款金额超过可退上限被拒
//   6) 正常退款：订单置 REFUNDED、权益回收、催收任务关闭
//   7) 一张订单第二张有效发票被拒；已开票退款先红冲
@SpringBootTest(properties = {
        // 测试环境通常没有 RabbitMQ，关掉监听容器避免刷屏
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
class BillingMoneyPathIT {

    private static final Long TENANT_ID = 1L;
    private static final Long OWNER_MEMBER_ID = 1L;
    private static final Long SUPPORT_ADMIN_ID = 100L;
    private static final Long SUPER_ADMIN_ID = 101L;
    private static final String PLAN_CODE = "TEAM";
    private static final String CHANNEL = "WECHAT";

    @Autowired
    private OrderService orderService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private RefundService refundService;
    @Autowired
    private InvoiceService invoiceService;
    @Autowired
    private SubscriptionService subscriptionService;
    @Autowired
    private DunningService dunningService;
    @Autowired
    private SubscriptionOrderMapper orderMapper;
    @Autowired
    private RefundOrderMapper refundOrderMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${teamcollab.payment.secret:teamcollab-dev-pay-secret}")
    private String paySecret;

    // 每个用例用独立流水号，避免 uk_channel_trade 撞车
    private static final AtomicInteger SEQ = new AtomicInteger(1000);

    @BeforeEach
    void cleanUp() {
        // 只清理演示租户的数据；顺序按"子表→父表"，虽然没有外键也照样能跑
        for (String sql : List.of(
                "DELETE FROM notification WHERE tenant_id = ?",
                "DELETE FROM outbox_event WHERE tenant_id = ?",
                "DELETE FROM dunning_task WHERE tenant_id = ?",
                "DELETE FROM invoice WHERE tenant_id = ?",
                "DELETE FROM refund_event WHERE tenant_id = ?",
                "DELETE FROM refund_order WHERE tenant_id = ?",
                "DELETE FROM order_event WHERE tenant_id = ?",
                "DELETE FROM subscription_order WHERE tenant_id = ?",
                "DELETE FROM tenant_subscription WHERE tenant_id = ?",
                "DELETE FROM coupon_redemption WHERE tenant_id = ?",
                "DELETE FROM operation_log WHERE tenant_id = ?")) {
            jdbcTemplate.update(sql, TENANT_ID);
        }
        // 回调流水没有 tenant_id，测试库直接清空
        jdbcTemplate.update("DELETE FROM payment_notify");
        jdbcTemplate.update("DELETE FROM refund_notify");
        asTenantOwner();
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
        TenantContext.clear();
    }

    @Test
    @DisplayName("下单：金额服务端重算，小计-折扣=应付")
    void createOrderComputesAmount() {
        OrderVO order = createOrder(12, 12);
        // 199×12 + 超席 2×20×12 = 2388 + 480 = 2868；年付八折 → 折扣 573.60；应付 2294.40
        assertEquals(new BigDecimal("2868.00"), order.getSubtotal());
        assertEquals(new BigDecimal("573.60"), order.getDiscount());
        assertEquals(new BigDecimal("2294.40"), order.getPayableAmount());
        assertEquals("PENDING", order.getStatus());
        assertEquals(2, order.getExtraSeatCount());
    }

    @Test
    @DisplayName("支付回调：重复推送不重复记账、不重复授予权益")
    void duplicateNotifyIsIdempotent() {
        OrderVO order = createOrder(12, 12);
        PaymentNotifyDTO notify = buildNotify(order.getOrderNo(), order.getPayableAmount());

        PaymentNotifyResultVO first = paymentService.handleNotify(notify);
        assertTrue(first.isSuccess());
        assertTrue(first.isFirstProcessed());

        // 同一笔流水再来一次
        PaymentNotifyResultVO second = paymentService.handleNotify(notify);
        assertTrue(second.isSuccess(), "重复回调必须回 success，否则渠道会一直重推");
        assertFalse(second.isFirstProcessed());

        assertEquals("EFFECTIVE", orderMapper.selectByOrderNo(order.getOrderNo()).getStatus());
        assertEquals(1, count("SELECT COUNT(1) FROM tenant_subscription WHERE tenant_id = ? "
                + "AND source_order_no = ?", TENANT_ID, order.getOrderNo()), "权益快照只能有一份");
        assertEquals(1, count("SELECT COUNT(1) FROM order_event WHERE order_no = ? "
                + "AND event_type = 'PAY_SUCCESS'", order.getOrderNo()), "支付事件只能记一次");
        // 6 个催收阶段：T7/T3/T1/O1/O7/SUSPEND
        assertEquals(6, count("SELECT COUNT(1) FROM dunning_task WHERE order_no = ?", order.getOrderNo()));
    }

    @Test
    @DisplayName("同单第二笔在途退款被拒（uk_order_active）")
    void secondActiveRefundRejected() {
        String orderNo = paidOrder(12, 12).getOrderNo();
        refundService.apply(buildRefundApply(orderNo));

        BusinessException e = assertThrows(BusinessException.class,
                () -> refundService.apply(buildRefundApply(orderNo)));
        assertEquals(409, e.getResultCode().getCode());
        assertTrue(e.getMessage().contains("进行中"), "提示应说明已有在途退款：" + e.getMessage());
    }

    @Test
    @DisplayName("初审人 = 终审人被拒（chk_refund_three_sep）")
    void reviewerCannotApprove() {
        String orderNo = paidOrder(12, 12).getOrderNo();
        RefundVO applied = refundService.apply(buildRefundApply(orderNo));

        asPlatformAdmin(SUPPORT_ADMIN_ID);
        refundService.review(applied.getRefundNo(), approvedReview());

        BusinessException e = assertThrows(BusinessException.class,
                () -> refundService.approve(applied.getRefundNo(), approvedFinal(null)));
        assertEquals(409, e.getResultCode().getCode());
        assertTrue(e.getMessage().contains("初审人"), "提示应说明初审与终审不能同人：" + e.getMessage());
    }

    @Test
    @DisplayName("退款金额超过可退上限被拒")
    void approveAmountOverLimitRejected() {
        String orderNo = paidOrder(12, 12).getOrderNo();
        RefundVO applied = refundService.apply(buildRefundApply(orderNo));

        asPlatformAdmin(SUPPORT_ADMIN_ID);
        refundService.review(applied.getRefundNo(), approvedReview());

        asPlatformAdmin(SUPER_ADMIN_ID);
        BigDecimal overLimit = applied.getRefundAmount().add(new BigDecimal("100.00"));
        BusinessException e = assertThrows(BusinessException.class,
                () -> refundService.approve(applied.getRefundNo(), approvedFinal(overLimit)));
        assertEquals(409, e.getResultCode().getCode());
        assertTrue(e.getMessage().contains("上限"), "提示应说明超过上限：" + e.getMessage());
    }

    @Test
    @DisplayName("正常退款：订单置 REFUNDED、权益回收、催收任务关闭")
    void refundCompletesAndRevokesEntitlement() {
        String orderNo = paidOrder(12, 12).getOrderNo();
        asTenantOwner();
        assertNotNull(subscriptionService.current(TENANT_ID), "支付后应有一份 ACTIVE 权益");

        RefundVO applied = refundService.apply(buildRefundApply(orderNo));
        asPlatformAdmin(SUPPORT_ADMIN_ID);
        refundService.review(applied.getRefundNo(), approvedReview());
        asPlatformAdmin(SUPER_ADMIN_ID);
        RefundVO refunded = refundService.approve(applied.getRefundNo(), approvedFinal(null));

        assertEquals("REFUNDED", refunded.getStatus());
        // 订单表带租户隔离，断言前先切回租户身份，否则查不到（平台账号没有租户上下文）
        asTenantOwner();
        assertEquals("REFUNDED", orderMapper.selectByOrderNo(orderNo).getStatus());
        // 权益被回收：退款单覆盖的整段服务期不该再有 ACTIVE 快照
        assertNull(subscriptionService.current(TENANT_ID), "退款后不应再有有效权益");
        // 催收任务全部结束
        assertEquals(0, count("SELECT COUNT(1) FROM dunning_task WHERE order_no = ? "
                + "AND status IN ('PENDING','RUNNING','SKIPPED')", orderNo));
        // 退款单不能重复处理
        assertEquals(1, count("SELECT COUNT(1) FROM refund_order WHERE order_no = ?", orderNo));
    }

    @Test
    @DisplayName("一张订单第二张有效发票被拒（uk_order_active）")
    void secondActiveInvoiceRejected() {
        String orderNo = paidOrder(12, 12).getOrderNo();
        asPlatformAdmin(SUPPORT_ADMIN_ID);
        invoiceService.issue(buildInvoice(orderNo, "INV-TEST-1"));

        BusinessException e = assertThrows(BusinessException.class,
                () -> invoiceService.issue(buildInvoice(orderNo, "INV-TEST-2")));
        assertEquals(409, e.getResultCode().getCode());
        assertTrue(e.getMessage().contains("有效发票"), e.getMessage());
    }

    @Test
    @DisplayName("已开票退款先红冲：原票 VOID，新票 RED 且指向原票")
    void refundRedFlushesInvoice() {
        String orderNo = paidOrder(12, 12).getOrderNo();
        asPlatformAdmin(SUPPORT_ADMIN_ID);
        Long invoiceId = invoiceService.issue(buildInvoice(orderNo, "INV-TEST-3")).getId();

        asTenantOwner();
        RefundVO applied = refundService.apply(buildRefundApply(orderNo));
        asPlatformAdmin(SUPPORT_ADMIN_ID);
        refundService.review(applied.getRefundNo(), approvedReview());
        asPlatformAdmin(SUPER_ADMIN_ID);
        refundService.approve(applied.getRefundNo(), approvedFinal(null));

        assertEquals("VOID", jdbcTemplate.queryForObject(
                "SELECT status FROM invoice WHERE id = ?", String.class, invoiceId));
        assertEquals(1, count("SELECT COUNT(1) FROM invoice WHERE order_no = ? AND status = 'RED' "
                + "AND red_of_invoice_id = ?", orderNo, invoiceId));
    }

    // ---- 测试辅助 ----

    private OrderVO createOrder(int months, int seats) {
        OrderCreateDTO dto = new OrderCreateDTO();
        dto.setPlanCode(PLAN_CODE);
        dto.setOrderType("NEW");
        dto.setBillingMonths(months);
        dto.setSeatCount(seats);
        dto.setChannel(CHANNEL);
        dto.setIdempotencyKey("it-" + SEQ.incrementAndGet());
        return orderService.create(dto);
    }

    private OrderVO paidOrder(int months, int seats) {
        OrderVO order = createOrder(months, seats);
        paymentService.handleNotify(buildNotify(order.getOrderNo(), order.getPayableAmount()));
        asTenantOwner();
        return order;
    }

    private PaymentNotifyDTO buildNotify(String orderNo, BigDecimal amount) {
        long timestamp = System.currentTimeMillis();
        String tradeNo = "WX-" + SEQ.incrementAndGet();
        PaymentNotifyDTO dto = new PaymentNotifyDTO();
        dto.setOrderNo(orderNo);
        dto.setChannel(CHANNEL);
        dto.setTradeNo(tradeNo);
        dto.setAmount(amount);
        dto.setCurrency("CNY");
        dto.setStatus("SUCCESS");
        dto.setTimestamp(timestamp);
        dto.setSign(sign(orderNo, tradeNo, amount, timestamp));
        return dto;
    }

    private RefundApplyDTO buildRefundApply(String orderNo) {
        RefundApplyDTO dto = new RefundApplyDTO();
        dto.setOrderNo(orderNo);
        dto.setReason("集成测试：团队缩减");
        dto.setReasonCode("SERVICE");
        dto.setWay("ORIGINAL");
        dto.setEvidence("测试凭据");
        return dto;
    }

    private RefundReviewDTO approvedReview() {
        RefundReviewDTO dto = new RefundReviewDTO();
        dto.setApproved(true);
        dto.setComment("订单与凭证已核实");
        return dto;
    }

    private RefundApproveDTO approvedFinal(BigDecimal amount) {
        RefundApproveDTO dto = new RefundApproveDTO();
        dto.setApproved(true);
        dto.setAmount(amount);
        dto.setComment("同意退款");
        return dto;
    }

    private InvoiceIssueDTO buildInvoice(String orderNo, String invoiceNo) {
        InvoiceIssueDTO dto = new InvoiceIssueDTO();
        dto.setOrderNo(orderNo);
        dto.setInvoiceType("NORMAL");
        dto.setTitle("测试科技有限公司");
        dto.setTaxNo("91310000TEST0001X");
        dto.setTaxRate(new BigDecimal("6.00"));
        dto.setInvoiceNo(invoiceNo);
        return dto;
    }

    // 与 HmacPaymentChannelGateway 的签名规则保持一致
    private String sign(String orderNo, String tradeNo, BigDecimal amount, long timestamp) {
        String amountText = amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
        String plain = orderNo + "|" + tradeNo + "|" + amountText + "|" + timestamp;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(paySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] bytes = mac.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("测试签名失败", e);
        }
    }

    private int count(String sql, Object... args) {
        Integer value = jdbcTemplate.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }

    private void asTenantOwner() {
        LoginUser user = new LoginUser();
        user.setPrincipalType("TENANT_MEMBER");
        user.setPrincipalId(OWNER_MEMBER_ID);
        user.setTenantMemberId(OWNER_MEMBER_ID);
        user.setTenantId(TENANT_ID);
        user.setUserName("林知远");
        UserContext.set(user);
        TenantContext.set(TENANT_ID);
    }

    private void asPlatformAdmin(Long adminId) {
        LoginUser user = new LoginUser();
        user.setPrincipalType("PLATFORM_ADMIN");
        user.setPrincipalId(adminId);
        user.setUserName("平台账号" + adminId);
        UserContext.set(user);
        // 平台账号没有租户上下文，这正是"平台写租户表要先 runAs"的验证点
        TenantContext.clear();
    }
}
