package com.teamcollab.service.billing.impl;

import com.teamcollab.context.UserContext;
import com.teamcollab.dto.ReconDiffResolveDTO;
import com.teamcollab.dto.ReconcileImportDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.billing.ChannelBillMapper;
import com.teamcollab.mapper.billing.ReconDiffMapper;
import com.teamcollab.mapper.billing.RefundOrderMapper;
import com.teamcollab.mapper.billing.SubscriptionOrderMapper;
import com.teamcollab.pojo.entity.ChannelBillEntity;
import com.teamcollab.pojo.entity.ReconDiffEntity;
import com.teamcollab.pojo.entity.RefundOrderEntity;
import com.teamcollab.pojo.entity.SubscriptionOrderEntity;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.audit.AuditLogService;
import com.teamcollab.service.billing.BillingConstants;
import com.teamcollab.service.billing.BizNoService;
import com.teamcollab.service.billing.ReconcileService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.ReconDiffVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// 对账服务实现。
// 比对维度：
//   收款账单 PAY   ↔ subscription_order.trade_no / payable_amount
//   退款账单 REFUND ↔ refund_order.refund_trade_no / refund_amount
// 差异类型：
//   MISSING_ORDER   账单有、本地无对应单（可能是串号或漏单）
//   AMOUNT_MISMATCH 金额对不上（最常见，通常是有手续费或人工改价）
//   MISSING_BILL    订单已支付但账单里没有（渠道次日才结算，需要关注）
@Service
public class ReconcileServiceImpl implements ReconcileService {

    private static final Logger log = LoggerFactory.getLogger(ReconcileServiceImpl.class);

    private final ChannelBillMapper channelBillMapper;
    private final ReconDiffMapper reconDiffMapper;
    private final SubscriptionOrderMapper orderMapper;
    private final RefundOrderMapper refundOrderMapper;
    private final BizNoService bizNoService;
    private final AuditLogService auditLogService;
    private final IdGenerator idGenerator;

    public ReconcileServiceImpl(ChannelBillMapper channelBillMapper,
                                ReconDiffMapper reconDiffMapper,
                                SubscriptionOrderMapper orderMapper,
                                RefundOrderMapper refundOrderMapper,
                                BizNoService bizNoService,
                                AuditLogService auditLogService,
                                IdGenerator idGenerator) {
        this.channelBillMapper = channelBillMapper;
        this.reconDiffMapper = reconDiffMapper;
        this.orderMapper = orderMapper;
        this.refundOrderMapper = refundOrderMapper;
        this.bizNoService = bizNoService;
        this.auditLogService = auditLogService;
        this.idGenerator = idGenerator;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int importAndCompare(ReconcileImportDTO dto) {
        if (dto.getBills() == null || dto.getBills().isEmpty()) {
            throw BusinessException.badRequest("账单明细不能为空");
        }

        // 1) 导入原始账单。INSERT IGNORE：重导整月账单不会报错也不会重复
        List<ChannelBillEntity> bills = new ArrayList<>(dto.getBills().size());
        for (ReconcileImportDTO.BillItem item : dto.getBills()) {
            ChannelBillEntity bill = new ChannelBillEntity();
            bill.setId(idGenerator.nextId());
            bill.setChannel(dto.getChannel());
            bill.setTradeNo(item.getTradeNo());
            bill.setBillType(item.getBillType());
            bill.setAmount(item.getAmount());
            bill.setFee(item.getFee() == null ? BigDecimal.ZERO : item.getFee());
            bill.setBillTime(item.getBillTime());
            bill.setRawBody(item.getRawBody());
            bills.add(bill);
        }
        channelBillMapper.batchInsert(bills);

        // 2) 逐笔比对
        int diffCount = 0;
        for (ChannelBillEntity bill : bills) {
            if ("PAY".equalsIgnoreCase(bill.getBillType())) {
                diffCount += comparePayBill(bill);
            } else if ("REFUND".equalsIgnoreCase(bill.getBillType())) {
                diffCount += compareRefundBill(bill);
            } else {
                log.warn("未知账单类型，跳过比对 tradeNo={} type={}", bill.getTradeNo(), bill.getBillType());
            }
        }

        // 3) 反向检查：本地已支付但账单里没有
        diffCount += checkMissingBills(dto);

        auditLogService.success("RECONCILE_IMPORT", "CHANNEL_BILL", null,
                "渠道 " + dto.getChannel() + " 导入 " + bills.size() + " 条，新增差异 " + diffCount + " 条");
        return diffCount;
    }

    @Override
    public PageResult<ReconDiffVO> listDiffs(String status, String channel, int page, int size) {
        int offset = (page - 1) * size;
        List<ReconDiffEntity> rows = reconDiffMapper.selectPage(status, channel, offset, size);
        long total = reconDiffMapper.countPageByCondition(status, channel);
        List<ReconDiffVO> items = new ArrayList<>(rows.size());
        for (ReconDiffEntity row : rows) {
            ReconDiffVO vo = new ReconDiffVO();
            BeanUtils.copyProperties(row, vo);
            items.add(vo);
        }
        return PageResult.of(page, size, total, items);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resolveDiff(Long id, ReconDiffResolveDTO dto) {
        if (!BillingConstants.DIFF_RESOLVED.equals(dto.getStatus())
                && !BillingConstants.DIFF_IGNORED.equals(dto.getStatus())) {
            throw BusinessException.badRequest("处理结论只能是 RESOLVED 或 IGNORED");
        }
        ReconDiffEntity diff = reconDiffMapper.selectById(id);
        if (diff == null) {
            throw BusinessException.notFound("差异记录不存在");
        }
        Long operatorId = UserContext.get() == null ? null : UserContext.get().getPrincipalId();
        int rows = reconDiffMapper.resolve(id, dto.getStatus(), operatorId, dto.getRemark());
        if (rows == 0) {
            throw BusinessException.conflict("该差异已被处理，请刷新后重试");
        }
        auditLogService.success("RECONCILE_RESOLVE", "RECON_DIFF", id,
                "处理差异 " + diff.getDiffNo() + "： " + dto.getRemark());
    }

    @Override
    public long countOpen() {
        return reconDiffMapper.countByStatus(BillingConstants.DIFF_OPEN);
    }

    // 收款账单比对：先按流水号找单，再比金额
    private int comparePayBill(ChannelBillEntity bill) {
        SubscriptionOrderEntity order = orderMapper.selectByTradeNoAcrossTenant(bill.getTradeNo());
        if (order == null) {
            return insertDiff(bill, null, BillingConstants.DIFF_MISSING_ORDER, nvl(bill.getAmount()));
        }
        BigDecimal payable = nvl(order.getPayableAmount());
        BigDecimal billAmount = nvl(bill.getAmount());
        if (payable.compareTo(billAmount) != 0) {
            // 差异金额记"账单 - 订单"，正数表示渠道多收
            return insertDiff(bill, order.getOrderNo(), BillingConstants.DIFF_AMOUNT_MISMATCH,
                    billAmount.subtract(payable));
        }
        return 0;
    }

    // 退款账单比对：按渠道退款流水号找退款单
    private int compareRefundBill(ChannelBillEntity bill) {
        RefundOrderEntity refund = refundOrderMapper.selectByRefundTradeNoAcrossTenant(bill.getTradeNo());
        if (refund == null) {
            return insertDiff(bill, null, BillingConstants.DIFF_MISSING_ORDER, nvl(bill.getAmount()));
        }
        BigDecimal refundAmount = nvl(refund.getRefundAmount());
        BigDecimal billAmount = nvl(bill.getAmount());
        if (refundAmount.compareTo(billAmount) != 0) {
            return insertDiff(bill, refund.getOrderNo(), BillingConstants.DIFF_AMOUNT_MISMATCH,
                    billAmount.subtract(refundAmount));
        }
        return 0;
    }

    // 反向检查：时间段内已支付的订单，账单里却没有对应收款记录
    private int checkMissingBills(ReconcileImportDTO dto) {
        LocalDateTime min = null;
        LocalDateTime max = null;
        Set<String> billTradeNos = new HashSet<>();
        for (ReconcileImportDTO.BillItem item : dto.getBills()) {
            billTradeNos.add(item.getTradeNo());
            if (min == null || item.getBillTime().isBefore(min)) {
                min = item.getBillTime();
            }
            if (max == null || item.getBillTime().isAfter(max)) {
                max = item.getBillTime();
            }
        }
        if (min == null || max == null) {
            return 0;
        }

        int count = 0;
        List<SubscriptionOrderEntity> paidOrders =
                orderMapper.selectPaidInWindow(dto.getChannel(), min, max);
        for (SubscriptionOrderEntity order : paidOrders) {
            if (order.getTradeNo() != null && billTradeNos.contains(order.getTradeNo())) {
                continue;
            }
            // 本地有单、渠道账单没有：可能渠道次日才结算，入池等人工确认
            ChannelBillEntity fakeBill = new ChannelBillEntity();
            fakeBill.setChannel(dto.getChannel());
            fakeBill.setTradeNo(order.getTradeNo());
            fakeBill.setBillType("PAY");
            fakeBill.setAmount(order.getPayableAmount());
            count += insertDiff(fakeBill, order.getOrderNo(), BillingConstants.DIFF_MISSING_BILL,
                    nvl(order.getPayableAmount()));
        }
        return count;
    }

    // 入池：同流水同类型已有 OPEN 记录就不再重复插入
    private int insertDiff(ChannelBillEntity bill, String orderNo, String diffType, BigDecimal amount) {
        int exists = reconDiffMapper.countOpen(bill.getChannel(), bill.getTradeNo(), diffType);
        if (exists > 0) {
            return 0;
        }
        ReconDiffEntity diff = new ReconDiffEntity();
        diff.setId(idGenerator.nextId());
        diff.setDiffNo(bizNoService.nextDiffNo());
        diff.setChannel(bill.getChannel());
        diff.setTradeNo(bill.getTradeNo());
        diff.setOrderNo(orderNo);
        diff.setDiffType(diffType);
        diff.setAmount(amount);
        diff.setStatus(BillingConstants.DIFF_OPEN);
        reconDiffMapper.insert(diff);
        log.info("对账差异入池 diffNo={} type={} tradeNo={} amount={}",
                diff.getDiffNo(), diffType, bill.getTradeNo(), amount);
        return 1;
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
