package com.teamcollab.service.billing.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.context.LoginUser;
import com.teamcollab.context.TenantContext;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.NotificationDispatchDTO;
import com.teamcollab.dto.RefundApplyDTO;
import com.teamcollab.dto.RefundApproveDTO;
import com.teamcollab.dto.RefundNotifyDTO;
import com.teamcollab.dto.RefundReviewDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.billing.OrderEventMapper;
import com.teamcollab.mapper.billing.RefundEventMapper;
import com.teamcollab.mapper.billing.RefundNotifyMapper;
import com.teamcollab.mapper.billing.RefundOrderMapper;
import com.teamcollab.mapper.billing.SubscriptionOrderMapper;
import com.teamcollab.pojo.entity.OrderEventEntity;
import com.teamcollab.pojo.entity.RefundEventEntity;
import com.teamcollab.pojo.entity.RefundNotifyEntity;
import com.teamcollab.pojo.entity.RefundOrderEntity;
import com.teamcollab.pojo.entity.SubscriptionOrderEntity;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.audit.AuditLogService;
import com.teamcollab.service.billing.BillingConstants;
import com.teamcollab.service.billing.BizNoService;
import com.teamcollab.service.billing.DunningService;
import com.teamcollab.service.billing.InvoiceService;
import com.teamcollab.service.billing.PaymentChannelGateway;
import com.teamcollab.service.billing.RefundService;
import com.teamcollab.service.billing.SubscriptionService;
import com.teamcollab.service.outbox.OutboxService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.RefundVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 退款服务实现。
// 金额模型（写死在这一个方法里，避免多处口径不一）：
//   基数 base      = 订单实付 payable_amount（券抵扣不退，所以基数已扣券）
//   总天数 total   = period_end - period_start + 1
//   已用 used      = min(today - period_start + 1, total)
//   应退 gross     = base × (total - used) / total
//   已用扣减 used_amount = base - gross
//   折扣扣回 discount_back = discount × used / total（年付折扣按已用周期收回）
//   上限           = base - 该订单已退与在途金额，超过一律拒绝
//
// 租户上下文说明：客服/超管操作时 TenantContext 为空，而 refund_order 有 tenant_id、
// 会被拦截器过滤。所以平台侧写操作统一 runAs 到单据所属租户。
@Service
public class RefundServiceImpl implements RefundService {

    private static final Logger log = LoggerFactory.getLogger(RefundServiceImpl.class);

    private final RefundOrderMapper refundOrderMapper;
    private final RefundEventMapper refundEventMapper;
    private final RefundNotifyMapper refundNotifyMapper;
    private final SubscriptionOrderMapper orderMapper;
    private final OrderEventMapper orderEventMapper;
    private final SubscriptionService subscriptionService;
    private final InvoiceService invoiceService;
    private final DunningService dunningService;
    private final PaymentChannelGateway gateway;
    private final OutboxService outboxService;
    private final AuditLogService auditLogService;
    private final BizNoService bizNoService;
    private final IdGenerator idGenerator;
    private final ObjectMapper objectMapper;

    public RefundServiceImpl(RefundOrderMapper refundOrderMapper,
                             RefundEventMapper refundEventMapper,
                             RefundNotifyMapper refundNotifyMapper,
                             SubscriptionOrderMapper orderMapper,
                             OrderEventMapper orderEventMapper,
                             SubscriptionService subscriptionService,
                             InvoiceService invoiceService,
                             DunningService dunningService,
                             PaymentChannelGateway gateway,
                             OutboxService outboxService,
                             AuditLogService auditLogService,
                             BizNoService bizNoService,
                             IdGenerator idGenerator,
                             ObjectMapper objectMapper) {
        this.refundOrderMapper = refundOrderMapper;
        this.refundEventMapper = refundEventMapper;
        this.refundNotifyMapper = refundNotifyMapper;
        this.orderMapper = orderMapper;
        this.orderEventMapper = orderEventMapper;
        this.subscriptionService = subscriptionService;
        this.invoiceService = invoiceService;
        this.dunningService = dunningService;
        this.gateway = gateway;
        this.outboxService = outboxService;
        this.auditLogService = auditLogService;
        this.bizNoService = bizNoService;
        this.idGenerator = idGenerator;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RefundVO apply(RefundApplyDTO dto) {
        LoginUser user = UserContext.require();
        // 租户侧申请必须带成员身份；平台账号走 applyBySupport
        Long applicantId = user.getTenantMemberId();
        if (applicantId == null) {
            throw BusinessException.forbidden("请使用团队成员身份申请退款");
        }
        SubscriptionOrderEntity order = orderMapper.selectByOrderNo(dto.getOrderNo());
        if (order == null) {
            throw BusinessException.notFound("订单不存在");
        }
        return doApply(dto, order, BillingConstants.APPLICANT_TENANT_MEMBER, applicantId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RefundVO applyBySupport(RefundApplyDTO dto) {
        LoginUser user = UserContext.require();
        if (!user.isPlatformAdmin()) {
            throw BusinessException.forbidden("只有平台客服可以代客户申请退款");
        }
        // 客服跨租户操作，用不带租户过滤的查询
        SubscriptionOrderEntity order = orderMapper.selectByOrderNoAcrossTenant(dto.getOrderNo());
        if (order == null) {
            throw BusinessException.notFound("订单不存在");
        }
        final RefundVO[] result = new RefundVO[1];
        // 写 refund_order 需要租户上下文，否则拦截器会把插入/查询过滤成空
        TenantContext.runAs(order.getTenantId(), () ->
                result[0] = doApply(dto, order, BillingConstants.APPLICANT_PLATFORM_ADMIN, user.getPrincipalId()));
        return result[0];
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RefundVO review(String refundNo, RefundReviewDTO dto) {
        RefundOrderEntity refund = requireAcrossTenant(refundNo);
        if (!BillingConstants.REFUND_APPLIED.equals(refund.getStatus())) {
            throw BusinessException.conflict("只有待初审的退款单可以初审");
        }
        final RefundVO[] result = new RefundVO[1];
        TenantContext.runAs(refund.getTenantId(), () -> result[0] = doReview(refund, dto));
        return result[0];
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RefundVO approve(String refundNo, RefundApproveDTO dto) {
        RefundOrderEntity refund = requireAcrossTenant(refundNo);
        if (!BillingConstants.REFUND_REVIEWING.equals(refund.getStatus())) {
            throw BusinessException.conflict("只有初审通过的退款单可以终审");
        }
        final RefundVO[] result = new RefundVO[1];
        TenantContext.runAs(refund.getTenantId(), () -> result[0] = doApprove(refund, dto));
        return result[0];
    }

    @Override
    public PageResult<RefundVO> myRefunds(String status, int page, int size) {
        int offset = (page - 1) * size;
        List<RefundOrderEntity> rows = refundOrderMapper.selectPage(status, offset, size);
        long total = refundOrderMapper.countPage(status);
        return PageResult.of(page, size, total, toVOList(rows));
    }

    @Override
    public PageResult<RefundVO> platformRefunds(Long tenantId, String status, int page, int size) {
        int offset = (page - 1) * size;
        List<RefundOrderEntity> rows = refundOrderMapper.selectPlatformPage(tenantId, status, offset, size);
        long total = refundOrderMapper.countPlatformPage(tenantId, status);
        return PageResult.of(page, size, total, toVOList(rows));
    }

    @Override
    public RefundVO detail(String refundNo) {
        // 租户用户按租户过滤；平台账号没有租户上下文时退化为跨租户查询
        RefundOrderEntity refund = refundOrderMapper.selectByRefundNo(refundNo);
        if (refund == null) {
            LoginUser user = UserContext.get();
            if (user != null && user.isPlatformAdmin()) {
                refund = refundOrderMapper.selectByRefundNoAcrossTenant(refundNo);
            }
        }
        if (refund == null) {
            throw BusinessException.notFound("退款单不存在");
        }
        return toVO(refund);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleNotify(RefundNotifyDTO dto) {
        // 验签：退款单号放在支付回调里 orderNo 的位置，签名规则一致
        boolean verified = gateway.verifyNotify(dto.getChannel(), dto.getRefundNo(), dto.getRefundTradeNo(),
                dto.getAmount(), dto.getTimestamp(), dto.getSign());
        if (!verified) {
            log.warn("退款回调验签失败，已丢弃 refundNo={} tradeNo={}", dto.getRefundNo(), dto.getRefundTradeNo());
            throw BusinessException.forbidden("退款回调验签失败");
        }

        RefundOrderEntity refund = requireAcrossTenant(dto.getRefundNo());
        if (BillingConstants.REFUND_REFUNDED.equals(refund.getStatus())) {
            // 重复回调：已经处理过，直接返回
            return;
        }
        if (!BillingConstants.REFUND_REFUNDING.equals(refund.getStatus())
                && !BillingConstants.REFUND_APPROVED.equals(refund.getStatus())) {
            throw BusinessException.conflict("退款单当前状态不允许回调处理：" + refund.getStatus());
        }
        TenantContext.runAs(refund.getTenantId(), () -> doHandleNotify(refund, dto));
    }

    @Override
    public BigDecimal refundableAmount(String orderNo) {
        SubscriptionOrderEntity order = orderMapper.selectByOrderNo(orderNo);
        if (order == null) {
            throw BusinessException.notFound("订单不存在");
        }
        BigDecimal paid = nvl(order.getPayableAmount());
        BigDecimal used = nvl(refundOrderMapper.sumRefundedByOrder(orderNo));
        BigDecimal remaining = paid.subtract(used);
        return remaining.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : remaining;
    }

    // ---- 以下方法都在目标租户上下文内执行 ----

    // 初审：核事实，不改金额
    private RefundVO doReview(RefundOrderEntity refund, RefundReviewDTO dto) {
        LoginUser user = UserContext.require();
        Long reviewerId = user.getPrincipalId();

        // 客服代申请的单，初审不能是同一个人——自己提的自己批等于没有初审
        if (BillingConstants.APPLICANT_PLATFORM_ADMIN.equals(refund.getApplicantType())
                && reviewerId != null && reviewerId.equals(refund.getApplicantId())) {
            throw BusinessException.conflict("初审人不能与申请人相同");
        }

        String toStatus = Boolean.TRUE.equals(dto.getApproved())
                ? BillingConstants.REFUND_REVIEWING : BillingConstants.REFUND_REJECTED;
        String rejectReason = Boolean.TRUE.equals(dto.getApproved()) ? null : dto.getComment();
        int rows = refundOrderMapper.finishReview(refund.getId(), reviewerId, toStatus, rejectReason);
        if (rows == 0) {
            throw BusinessException.conflict("退款单状态已变更，请刷新后重试");
        }

        appendEvent(refund, "REVIEW", refund.getStatus(), toStatus,
                BillingConstants.OPERATOR_PLATFORM_ADMIN, reviewerId,
                Map.of("approved", String.valueOf(dto.getApproved()),
                        "comment", dto.getComment() == null ? "" : dto.getComment()));
        auditLogService.success("REFUND_REVIEW", "REFUND", refund.getId(),
                "退款单 " + refund.getRefundNo() + " 初审"
                        + (Boolean.TRUE.equals(dto.getApproved()) ? "通过" : "驳回"));
        return toVO(reload(refund.getId()));
    }

    // 终审：定金额、红冲发票、发起原路退回、回收权益
    private RefundVO doApprove(RefundOrderEntity refund, RefundApproveDTO dto) {
        LoginUser user = UserContext.require();
        Long approverId = user.getPrincipalId();

        // 初审 ≠ 终审：这是数据库 CHECK 也兜着的一条底线
        if (refund.getReviewerId() != null && refund.getReviewerId().equals(approverId)) {
            throw BusinessException.conflict("终审人不能与初审人相同");
        }

        if (!Boolean.TRUE.equals(dto.getApproved())) {
            refundOrderMapper.finishApprove(refund.getId(), approverId,
                    refund.getRefundAmount(), BillingConstants.REFUND_REJECTED, dto.getComment());
            appendEvent(refund, "REJECT", refund.getStatus(), BillingConstants.REFUND_REJECTED,
                    BillingConstants.OPERATOR_PLATFORM_ADMIN, approverId,
                    Map.of("reason", dto.getComment() == null ? "" : dto.getComment()));
            auditLogService.success("REFUND_REJECT", "REFUND", refund.getId(),
                    "退款单 " + refund.getRefundNo() + " 终审驳回：" + dto.getComment());
            return toVO(reload(refund.getId()));
        }

        // 终审通过前用当前日期重算一次：初审到终审之间的已用天数要扣掉
        SubscriptionOrderEntity order = orderMapper.selectByOrderNo(refund.getOrderNo());
        if (order == null) {
            throw BusinessException.notFound("原订单不存在");
        }
        computeAmounts(order, refund);
        BigDecimal approvedAmount = refund.getRefundAmount();
        // 超管可以下调（客户已使用更多服务），但不能上调超过服务端算出的上限
        if (dto.getAmount() != null && dto.getAmount().compareTo(BigDecimal.ZERO) > 0) {
            if (dto.getAmount().compareTo(approvedAmount) > 0) {
                throw BusinessException.conflict("退款金额不得超过服务端算出的可退上限 "
                        + approvedAmount.toPlainString());
            }
            approvedAmount = dto.getAmount().setScale(2, RoundingMode.HALF_UP);
        }
        if (approvedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw BusinessException.conflict("应退金额为 0，请驳回并说明原因");
        }

        // 已开票的订单先红冲再退款
        Long redInvoiceId = invoiceService.redFlushForRefund(order.getOrderNo(), refund.getTenantId(),
                approverId, "退款红冲：" + refund.getRefundNo());
        refund.setInvoiceId(redInvoiceId);

        int rows = refundOrderMapper.finishApprove(refund.getId(), approverId,
                approvedAmount, BillingConstants.REFUND_APPROVED, null);
        if (rows == 0) {
            throw BusinessException.conflict("退款单状态已变更，请刷新后重试");
        }

        // 发起渠道退款。内置网关是同步的，直接返回流水号并置为已退款；
        // 接真实渠道时这里只置 REFUNDING，等 /api/refund-notifies 回调再置 REFUNDED
        String refundTradeNo = gateway.refund(order.getChannel(), refund.getRefundNo(),
                order.getOrderNo(), approvedAmount);
        completeRefund(refund, order, refundTradeNo, approvedAmount,
                BillingConstants.OPERATOR_PLATFORM_ADMIN, approverId);

        appendEvent(refund, "APPROVE", BillingConstants.REFUND_REVIEWING,
                BillingConstants.REFUND_REFUNDED, BillingConstants.OPERATOR_PLATFORM_ADMIN, approverId,
                Map.of("refundAmount", approvedAmount.toPlainString(), "refundTradeNo", refundTradeNo));
        auditLogService.success("REFUND_APPROVE", "REFUND", refund.getId(),
                "退款单 " + refund.getRefundNo() + " 终审通过，退款 " + approvedAmount.toPlainString());

        return toVO(reload(refund.getId()));
    }

    // 申请落库：算金额 → 插入（唯一键挡并发）→ 事件 → 通知
    private RefundVO doApply(RefundApplyDTO dto, SubscriptionOrderEntity order,
                             String applicantType, Long applicantId) {
        if (!BillingConstants.ORDER_PAID.equals(order.getStatus())
                && !BillingConstants.ORDER_EFFECTIVE.equals(order.getStatus())
                && !BillingConstants.ORDER_REFUNDING.equals(order.getStatus())) {
            throw BusinessException.conflict("只有已支付的订单可以申请退款");
        }
        if (!"ORIGINAL".equals(dto.getWay()) && !"BANK".equals(dto.getWay())) {
            throw BusinessException.badRequest("退款方式只能是 ORIGINAL 或 BANK");
        }

        RefundOrderEntity refund = new RefundOrderEntity();
        refund.setId(idGenerator.nextId());
        refund.setRefundNo(bizNoService.nextRefundNo());
        refund.setOrderNo(order.getOrderNo());
        refund.setTenantId(order.getTenantId());
        refund.setAmount(dto.getAmount() == null ? BigDecimal.ZERO : dto.getAmount());
        refund.setReason(dto.getReason());
        refund.setReasonCode(dto.getReasonCode());
        refund.setNote(dto.getNote());
        refund.setEvidence(dto.getEvidence());
        refund.setWay(dto.getWay());
        refund.setStatus(BillingConstants.REFUND_APPLIED);
        refund.setApplicantType(applicantType);
        refund.setApplicantId(applicantId);
        refund.setRetryCount(0);
        refund.setVersion(0);
        refund.setAppliedTime(LocalDateTime.now());
        computeAmounts(order, refund);

        try {
            refundOrderMapper.insert(refund);
        } catch (DuplicateKeyException e) {
            // uk_order_active(order_no, active_slot)：同单只能有一笔在途
            throw BusinessException.conflict("该订单已有一笔进行中的退款");
        }

        appendEvent(refund, "APPLY", null, BillingConstants.REFUND_APPLIED,
                BillingConstants.OPERATOR_TENANT_MEMBER, applicantId,
                Map.of("reason", dto.getReason(), "way", dto.getWay(),
                        "refundAmount", refund.getRefundAmount().toPlainString()));
        auditLogService.success("REFUND_APPLY", "REFUND", refund.getId(),
                "订单 " + order.getOrderNo() + " 申请退款 " + refund.getRefundAmount().toPlainString());
        publishNotification(refund, "REFUND_APPLIED", "/billing/refunds/" + refund.getRefundNo());
        return toVO(refund);
    }

    // 退款回调的业务处理，在退款单所属租户上下文内执行
    private void doHandleNotify(RefundOrderEntity refund, RefundNotifyDTO dto) {
        recordRefundNotify(dto);

        if (!"SUCCESS".equalsIgnoreCase(dto.getStatus())) {
            refundOrderMapper.markFailed(refund.getId(), "渠道退款失败：" + dto.getStatus());
            appendEvent(refund, "FAIL", refund.getStatus(), BillingConstants.REFUND_FAILED,
                    BillingConstants.OPERATOR_CHANNEL, null, Map.of("tradeNo", dto.getRefundTradeNo()));
            return;
        }

        SubscriptionOrderEntity order = orderMapper.selectByOrderNo(refund.getOrderNo());
        completeRefund(refund, order, dto.getRefundTradeNo(), refund.getRefundAmount(),
                BillingConstants.OPERATOR_CHANNEL, null);
        appendEvent(refund, "REFUND", refund.getStatus(), BillingConstants.REFUND_REFUNDED,
                BillingConstants.OPERATOR_CHANNEL, null, Map.of("tradeNo", dto.getRefundTradeNo()));
    }

    // 金额计算：所有退款口径的唯一实现
    private void computeAmounts(SubscriptionOrderEntity order, RefundOrderEntity refund) {
        BigDecimal paid = nvl(order.getPayableAmount());
        BigDecimal refunded = nvl(refundOrderMapper.sumRefundedByOrder(order.getOrderNo()));
        BigDecimal maxRefundable = paid.subtract(refunded);
        if (maxRefundable.compareTo(BigDecimal.ZERO) <= 0) {
            throw BusinessException.conflict("该订单已无可退金额");
        }

        LocalDate start = order.getPeriodStart();
        LocalDate end = order.getPeriodEnd();
        if (start == null || end == null) {
            throw BusinessException.conflict("订单缺少服务期，无法计算退款金额");
        }
        long totalDays = ChronoUnit.DAYS.between(start, end) + 1;
        if (totalDays <= 0) {
            throw BusinessException.conflict("订单服务期异常，无法计算退款金额");
        }
        long elapsed = ChronoUnit.DAYS.between(start, LocalDate.now()) + 1;
        long usedDays = Math.max(0, Math.min(elapsed, totalDays));
        long remainingDays = totalDays - usedDays;

        BigDecimal gross = paid.multiply(BigDecimal.valueOf(remainingDays))
                .divide(BigDecimal.valueOf(totalDays), 2, RoundingMode.HALF_UP);
        if (gross.compareTo(maxRefundable) > 0) {
            gross = maxRefundable;
        }
        if (gross.compareTo(BigDecimal.ZERO) <= 0) {
            throw BusinessException.conflict("服务期已结束，无可退金额");
        }

        refund.setRefundAmount(gross);
        refund.setUsedAmount(paid.subtract(gross).setScale(2, RoundingMode.HALF_UP));
        // 年付折扣按已用周期收回：只记录，用于财务口径说明
        BigDecimal discount = nvl(order.getDiscount());
        refund.setDiscountBack(discount.multiply(BigDecimal.valueOf(usedDays))
                .divide(BigDecimal.valueOf(totalDays), 2, RoundingMode.HALF_UP));
        // 券抵扣不退，记录在案便于向客户解释
        refund.setCouponAmount(nvl(order.getCouponAmount()));
        // 渠道手续费暂不向客户收取，留字段给后续按渠道策略填充
        refund.setFee(BigDecimal.ZERO);
    }

    // 退款完成：订单置 REFUNDED、回收权益、停掉催收、通知客户
    private void completeRefund(RefundOrderEntity refund, SubscriptionOrderEntity order,
                                String refundTradeNo, BigDecimal amount,
                                String operatorType, Long operatorId) {
        int rows = refundOrderMapper.markRefunded(refund.getId(), refundTradeNo);
        if (rows == 0) {
            // 并发回调或已经处理过：直接返回，不要重复回收权益
            log.info("退款单已是终态，跳过重复处理 refundNo={}", refund.getRefundNo());
            return;
        }
        if (order != null) {
            orderMapper.updateStatus(order.getOrderNo(),
                    BillingConstants.ORDER_EFFECTIVE, BillingConstants.ORDER_REFUNDED);
            orderMapper.updateStatus(order.getOrderNo(),
                    BillingConstants.ORDER_PAID, BillingConstants.ORDER_REFUNDED);
            orderMapper.updateStatus(order.getOrderNo(),
                    BillingConstants.ORDER_REFUNDING, BillingConstants.ORDER_REFUNDED);

            // 权益回收：当前已在租户上下文内（平台侧由调用方 runAs），直接调用
            subscriptionService.revokeForRefund(order.getOrderNo(), order.getTenantId());

            // 客户已退款，这个订单的催收任务全部结束
            dunningService.markDoneByOrder(order.getOrderNo());

            OrderEventEntity orderEvent = new OrderEventEntity();
            orderEvent.setId(idGenerator.nextId());
            orderEvent.setTenantId(order.getTenantId());
            orderEvent.setOrderNo(order.getOrderNo());
            orderEvent.setEventType("REFUND");
            orderEvent.setFromStatus(order.getStatus());
            orderEvent.setToStatus(BillingConstants.ORDER_REFUNDED);
            orderEvent.setOperatorType(operatorType);
            orderEvent.setOperatorId(operatorId);
            orderEvent.setPayload(toJson(Map.of("refundNo", refund.getRefundNo(),
                    "amount", amount.toPlainString())));
            orderEventMapper.insert(orderEvent);
        }
        publishNotification(refund, "REFUND_DONE", "/billing/refunds/" + refund.getRefundNo());
    }

    private void recordRefundNotify(RefundNotifyDTO dto) {
        RefundNotifyEntity notify = new RefundNotifyEntity();
        notify.setId(idGenerator.nextId());
        notify.setRefundNo(dto.getRefundNo());
        notify.setChannel(dto.getChannel());
        notify.setRefundTradeNo(dto.getRefundTradeNo());
        notify.setAmount(dto.getAmount());
        notify.setVerifyPass(1);
        notify.setRawBody(toJson(dto));
        try {
            refundNotifyMapper.insert(notify);
        } catch (DuplicateKeyException e) {
            // 同一笔退款回调重复到达：流水不重复记，业务由状态机挡住
            log.info("重复退款回调 refundNo={} tradeNo={}", dto.getRefundNo(), dto.getRefundTradeNo());
        }
    }

    private void appendEvent(RefundOrderEntity refund, String type, String from, String to,
                             String operatorType, Long operatorId, Map<String, Object> payload) {
        RefundEventEntity event = new RefundEventEntity();
        event.setId(idGenerator.nextId());
        event.setTenantId(refund.getTenantId());
        event.setRefundNo(refund.getRefundNo());
        event.setEventType(type);
        event.setFromStatus(from);
        event.setToStatus(to);
        event.setOperatorType(operatorType);
        event.setOperatorId(operatorId);
        event.setPayload(toJson(payload));
        refundEventMapper.insert(event);
    }

    private void publishNotification(RefundOrderEntity refund, String templateCode, String linkUrl) {
        NotificationDispatchDTO dispatch = new NotificationDispatchDTO();
        dispatch.setTenantId(refund.getTenantId());
        dispatch.setTemplateCode(templateCode);
        dispatch.setScene(BillingConstants.SCENE_BILLING);
        dispatch.setReceivers("TENANT_ADMIN");
        dispatch.setBizType("REFUND");
        dispatch.setBizNo(refund.getRefundNo());
        dispatch.setLinkUrl(linkUrl);
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("refundNo", refund.getRefundNo());
        variables.put("orderNo", refund.getOrderNo());
        variables.put("amount", refund.getRefundAmount() == null ? "0.00" : refund.getRefundAmount().toPlainString());
        dispatch.setVariables(variables);

        outboxService.append("REFUND", refund.getRefundNo(),
                templateCode, "billing.notification." + templateCode.toLowerCase(),
                objectMapper.convertValue(dispatch, Map.class));
    }

    private RefundOrderEntity requireAcrossTenant(String refundNo) {
        RefundOrderEntity refund = refundOrderMapper.selectByRefundNoAcrossTenant(refundNo);
        if (refund == null) {
            throw BusinessException.notFound("退款单不存在");
        }
        return refund;
    }

    // 重新读一次拿最新状态（状态机字段刚被改过）
    private RefundOrderEntity reload(Long id) {
        RefundOrderEntity refund = refundOrderMapper.selectById(id);
        if (refund == null) {
            throw BusinessException.notFound("退款单不存在");
        }
        return refund;
    }

    private List<RefundVO> toVOList(List<RefundOrderEntity> rows) {
        List<RefundVO> items = new ArrayList<>(rows.size());
        for (RefundOrderEntity row : rows) {
            items.add(toVO(row));
        }
        return items;
    }

    private RefundVO toVO(RefundOrderEntity entity) {
        RefundVO vo = new RefundVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("退款事件负载序列化失败", e);
        }
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
