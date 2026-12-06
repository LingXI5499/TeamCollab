package com.teamcollab.service.billing.impl;

import com.teamcollab.context.TenantContext;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.InvoiceIssueDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.billing.InvoiceMapper;
import com.teamcollab.mapper.billing.SubscriptionOrderMapper;
import com.teamcollab.pojo.entity.InvoiceEntity;
import com.teamcollab.pojo.entity.SubscriptionOrderEntity;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.audit.AuditLogService;
import com.teamcollab.service.billing.BillingConstants;
import com.teamcollab.service.billing.BizNoService;
import com.teamcollab.service.billing.InvoiceService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.InvoiceVO;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 发票服务实现。
// 金额一律取订单实付（payable_amount），不采信前端传的金额：
// 发票金额写错比订单金额写错更难补救——要作废、要红冲、还要通知客户。
//
// 租户上下文说明：平台账号调接口时 TenantContext 为空，而 invoice 表有 tenant_id、
// 会被拦截器过滤。所以平台侧写操作统一 runAs 到单据所属租户，读取则用跨租户查询。
@Service
public class InvoiceServiceImpl implements InvoiceService {

    private final InvoiceMapper invoiceMapper;
    private final SubscriptionOrderMapper orderMapper;
    private final BizNoService bizNoService;
    private final AuditLogService auditLogService;
    private final IdGenerator idGenerator;

    public InvoiceServiceImpl(InvoiceMapper invoiceMapper,
                              SubscriptionOrderMapper orderMapper,
                              BizNoService bizNoService,
                              AuditLogService auditLogService,
                              IdGenerator idGenerator) {
        this.invoiceMapper = invoiceMapper;
        this.orderMapper = orderMapper;
        this.bizNoService = bizNoService;
        this.auditLogService = auditLogService;
        this.idGenerator = idGenerator;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InvoiceVO issue(InvoiceIssueDTO dto) {
        SubscriptionOrderEntity order = orderMapper.selectByOrderNoAcrossTenant(dto.getOrderNo());
        if (order == null) {
            throw BusinessException.notFound("订单不存在");
        }
        // 只有真正收到钱才能开票
        if (!BillingConstants.ORDER_PAID.equals(order.getStatus())
                && !BillingConstants.ORDER_EFFECTIVE.equals(order.getStatus())) {
            throw BusinessException.conflict("订单未支付或已退款，不能开票");
        }
        final InvoiceVO[] result = new InvoiceVO[1];
        TenantContext.runAs(order.getTenantId(), () -> result[0] = doIssue(order, dto));
        return result[0];
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InvoiceVO voidInvoice(Long id, String reason) {
        InvoiceEntity original = invoiceMapper.selectByIdAcrossTenant(id);
        if (original == null) {
            throw BusinessException.notFound("发票不存在");
        }
        if (BillingConstants.INVOICE_VOID.equals(original.getStatus())
                || BillingConstants.INVOICE_RED.equals(original.getStatus())) {
            throw BusinessException.conflict("发票已作废或已红冲，无需重复操作");
        }
        final InvoiceVO[] result = new InvoiceVO[1];
        TenantContext.runAs(original.getTenantId(), () ->
                result[0] = toVO(doRedFlush(original, currentActorId(), reason)));
        return result[0];
    }

    @Override
    public PageResult<InvoiceVO> platformList(Long tenantId, String orderNo, String status, int page, int size) {
        int offset = (page - 1) * size;
        List<InvoiceEntity> rows = invoiceMapper.selectPlatformPage(tenantId, orderNo, status, offset, size);
        long total = invoiceMapper.countPlatformPage(tenantId, orderNo, status);
        return PageResult.of(page, size, total, toVOList(rows));
    }

    @Override
    public PageResult<InvoiceVO> myInvoices(String status, int page, int size) {
        int offset = (page - 1) * size;
        List<InvoiceEntity> rows = invoiceMapper.selectPage(status, offset, size);
        long total = invoiceMapper.countPage(status);
        return PageResult.of(page, size, total, toVOList(rows));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long redFlushForRefund(String orderNo, Long tenantId, Long operatorId, String reason) {
        final Long[] result = new Long[1];
        // 退款链路没有登录租户上下文，切到订单所属租户再查有效票
        TenantContext.runAs(tenantId, () -> {
            List<InvoiceEntity> active = invoiceMapper.selectActiveByOrderNo(orderNo);
            if (active.isEmpty()) {
                // 没开票就不用红冲，退款照常走
                result[0] = null;
                return;
            }
            // 有效票最多一张（唯一键保证），取第一张即可
            result[0] = doRedFlush(active.get(0), operatorId, reason).getId();
        });
        return result[0];
    }

    // 开票落库：必须在订单所属租户上下文里执行
    private InvoiceVO doIssue(SubscriptionOrderEntity order, InvoiceIssueDTO dto) {
        BigDecimal amount = order.getPayableAmount() == null ? BigDecimal.ZERO : order.getPayableAmount();
        BigDecimal taxRate = dto.getTaxRate() == null ? BigDecimal.ZERO : dto.getTaxRate();
        // 价税合计已含税，税额 = 合计 - 合计 / (1 + 税率)
        BigDecimal taxAmount = BigDecimal.ZERO;
        if (taxRate.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal divisor = BigDecimal.ONE.add(
                    taxRate.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
            taxAmount = amount.subtract(amount.divide(divisor, 2, RoundingMode.HALF_UP));
        }

        InvoiceEntity invoice = new InvoiceEntity();
        invoice.setId(idGenerator.nextId());
        invoice.setTenantId(order.getTenantId());
        invoice.setOrderNo(order.getOrderNo());
        invoice.setInvoiceType(dto.getInvoiceType());
        invoice.setTitle(dto.getTitle());
        invoice.setTaxNo(dto.getTaxNo());
        invoice.setAmount(amount);
        invoice.setTaxRate(taxRate);
        invoice.setTaxAmount(taxAmount);
        invoice.setStatus(dto.getInvoiceNo() == null || dto.getInvoiceNo().isBlank()
                ? BillingConstants.INVOICE_PENDING : BillingConstants.INVOICE_ISSUED);
        invoice.setInvoiceNo(dto.getInvoiceNo());
        invoice.setApplicantId(currentActorId());
        invoice.setIssuedTime(BillingConstants.INVOICE_ISSUED.equals(invoice.getStatus())
                ? LocalDateTime.now() : null);

        try {
            invoiceMapper.insert(invoice);
        } catch (DuplicateKeyException e) {
            // uk_order_active：一张订单同时只能有一张有效票
            throw BusinessException.conflict("该订单已存在有效发票，请先作废再重开");
        }

        auditLogService.success("INVOICE_ISSUE", "INVOICE", invoice.getId(),
                "订单 " + order.getOrderNo() + " 开票，金额 " + amount.toPlainString());
        return toVO(invoice);
    }

    // 红冲：原票置 VOID（释放 active_slot），另起一张负数票指向原票
    private InvoiceEntity doRedFlush(InvoiceEntity original, Long operatorId, String reason) {
        invoiceMapper.markVoid(original.getId());

        InvoiceEntity red = new InvoiceEntity();
        red.setId(idGenerator.nextId());
        red.setTenantId(original.getTenantId());
        red.setOrderNo(original.getOrderNo());
        red.setInvoiceNo(bizNoService.nextInvoiceNo() + "-R");
        red.setInvoiceType(original.getInvoiceType());
        red.setTitle(original.getTitle());
        red.setTaxNo(original.getTaxNo());
        // 红冲金额取负：对账时正负相加为 0，一眼能看出这笔已经冲掉
        red.setAmount(original.getAmount() == null ? BigDecimal.ZERO : original.getAmount().negate());
        red.setTaxRate(original.getTaxRate());
        red.setTaxAmount(original.getTaxAmount() == null ? BigDecimal.ZERO : original.getTaxAmount().negate());
        red.setStatus(BillingConstants.INVOICE_RED);
        red.setRedOfInvoiceId(original.getId());
        red.setApplicantId(operatorId);
        red.setIssuedTime(LocalDateTime.now());
        // RED 不占 active_slot，所以这里不会被 uk_order_active 挡住
        invoiceMapper.insert(red);

        auditLogService.success("INVOICE_RED", "INVOICE", original.getId(),
                "红冲发票 " + original.getInvoiceNo() + "，原因：" + reason);
        return red;
    }

    private List<InvoiceVO> toVOList(List<InvoiceEntity> rows) {
        List<InvoiceVO> items = new ArrayList<>(rows.size());
        for (InvoiceEntity row : rows) {
            items.add(toVO(row));
        }
        return items;
    }

    private InvoiceVO toVO(InvoiceEntity entity) {
        InvoiceVO vo = new InvoiceVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private Long currentActorId() {
        if (UserContext.get() == null) {
            return null;
        }
        // 发票是平台开给租户的，操作人记平台账号 ID；租户自己申请时记成员 ID
        return UserContext.get().isPlatformAdmin()
                ? UserContext.get().getPrincipalId()
                : UserContext.get().getTenantMemberId();
    }
}
