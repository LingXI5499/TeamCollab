package com.teamcollab.service.billing.impl;

import com.teamcollab.dto.PlanCreateDTO;
import com.teamcollab.dto.PlanPriceDTO;
import com.teamcollab.dto.PlanUpdateDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.billing.PackagePlanMapper;
import com.teamcollab.pojo.entity.PackagePlanEntity;
import com.teamcollab.service.billing.PlanService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.PlanVO;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// 套餐服务实现。
// 三条硬规则：
//   1) 有历史版本的套餐不允许"原地改价"，只能新增版本（否则订单快照对不上）
//   2) 同一编码同一时刻只有一个版本在售（offlineOthers 保证）
//   3) 下架不影响已生效订阅，订阅看的是自己的权益快照
// 显式指定 Bean 名，避免与周/日计划的 PlanServiceImpl 同名冲突。
@Service("billingPlanServiceImpl")
public class PlanServiceImpl implements PlanService {

    private final PackagePlanMapper planMapper;
    private final IdGenerator idGenerator;

    public PlanServiceImpl(PackagePlanMapper planMapper, IdGenerator idGenerator) {
        this.planMapper = planMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public List<PlanVO> listLatest() {
        List<PackagePlanEntity> entities = planMapper.selectLatestList();
        List<PlanVO> result = new ArrayList<>(entities.size());
        for (PackagePlanEntity entity : entities) {
            result.add(toVO(entity));
        }
        return result;
    }

    @Override
    public PlanVO detail(Long id) {
        return toVO(requireById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlanVO create(PlanCreateDTO dto) {
        // 编码已存在时不允许再建：改价请走 changePrice，否则会出现两条 version=1
        Integer maxVersion = planMapper.selectMaxVersion(dto.getPlanCode());
        if (maxVersion != null) {
            throw BusinessException.conflict("套餐编码已存在，改价请使用改价接口");
        }

        PackagePlanEntity entity = new PackagePlanEntity();
        entity.setId(idGenerator.nextId());
        entity.setPlanCode(dto.getPlanCode());
        entity.setPlanName(dto.getPlanName());
        entity.setMonthlyPrice(dto.getMonthlyPrice());
        // 年付折扣缺省 0.80（八折）；传 0 视为"不打折"由调用方显式给 1.00
        entity.setYearDiscount(dto.getYearDiscount() == null ? new BigDecimal("0.80") : dto.getYearDiscount());
        entity.setSeatLimit(dto.getSeatLimit() == null ? 3 : dto.getSeatLimit());
        entity.setSeatPrice(dto.getSeatPrice() == null ? BigDecimal.ZERO : dto.getSeatPrice());
        entity.setProjectLimit(dto.getProjectLimit() == null ? 5 : dto.getProjectLimit());
        entity.setAuditDays(dto.getAuditDays() == null ? 90 : dto.getAuditDays());
        entity.setCustomRoleLimit(dto.getCustomRoleLimit() == null ? 2 : dto.getCustomRoleLimit());
        entity.setStorageGb(dto.getStorageGb() == null ? 1 : dto.getStorageGb());
        entity.setApiLimit(dto.getApiLimit() == null ? 0 : dto.getApiLimit());
        entity.setTrialDays(dto.getTrialDays() == null ? 0 : dto.getTrialDays());
        entity.setFeatureJson(dto.getFeatureJson());
        entity.setPlanVersion(1);
        entity.setEffectiveFrom(dto.getEffectiveFrom() == null ? LocalDate.now() : dto.getEffectiveFrom());
        entity.setEffectiveTo(dto.getEffectiveTo());
        entity.setStatus(1);

        planMapper.insert(entity);
        return toVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlanVO update(Long id, PlanUpdateDTO dto) {
        PackagePlanEntity entity = requireById(id);
        entity.setPlanName(dto.getPlanName());
        if (dto.getSeatLimit() != null) {
            entity.setSeatLimit(dto.getSeatLimit());
        }
        if (dto.getSeatPrice() != null) {
            entity.setSeatPrice(dto.getSeatPrice());
        }
        if (dto.getProjectLimit() != null) {
            entity.setProjectLimit(dto.getProjectLimit());
        }
        if (dto.getAuditDays() != null) {
            entity.setAuditDays(dto.getAuditDays());
        }
        if (dto.getCustomRoleLimit() != null) {
            entity.setCustomRoleLimit(dto.getCustomRoleLimit());
        }
        if (dto.getStorageGb() != null) {
            entity.setStorageGb(dto.getStorageGb());
        }
        if (dto.getApiLimit() != null) {
            entity.setApiLimit(dto.getApiLimit());
        }
        if (dto.getTrialDays() != null) {
            entity.setTrialDays(dto.getTrialDays());
        }
        if (dto.getFeatureJson() != null) {
            entity.setFeatureJson(dto.getFeatureJson());
        }
        if (dto.getStatus() != null) {
            entity.setStatus(dto.getStatus());
        }
        planMapper.updateContent(entity);
        return toVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlanVO changePrice(Long id, PlanPriceDTO dto) {
        PackagePlanEntity current = requireById(id);
        // 只允许对"最新版本"改价：对旧版本改价会插到版本链中间，历史订单无从解释
        Integer maxVersion = planMapper.selectMaxVersion(current.getPlanCode());
        if (maxVersion != null && !maxVersion.equals(current.getPlanVersion())) {
            throw BusinessException.conflict("只能对最新版本改价，请先刷新套餐列表");
        }

        PackagePlanEntity next = new PackagePlanEntity();
        // 复制权益，只替换价格：改价不改权益，避免一次操作两种变更混在一起
        BeanUtils.copyProperties(current, next);
        next.setId(idGenerator.nextId());
        next.setPlanVersion(current.getPlanVersion() + 1);
        next.setMonthlyPrice(dto.getMonthlyPrice());
        next.setYearDiscount(dto.getYearDiscount());
        next.setSeatPrice(dto.getSeatPrice());
        next.setEffectiveFrom(dto.getEffectiveFrom() == null ? LocalDate.now() : dto.getEffectiveFrom());
        next.setStatus(1);

        planMapper.insert(next);
        // 旧版本下架但不删除：历史订单要能按 plan_version 查到当时的权益
        planMapper.offlineOthers(next.getPlanCode(), next.getId());
        return toVO(next);
    }

    @Override
    public PlanVO requireOnSale(String planCode) {
        PackagePlanEntity latest = planMapper.selectLatestByCode(planCode);
        if (latest == null) {
            throw BusinessException.badRequest("套餐不存在：" + planCode);
        }
        if (latest.getStatus() == null || latest.getStatus() != 1) {
            throw BusinessException.conflict("套餐已下架，请选择其它套餐");
        }
        return toVO(latest);
    }

    private PackagePlanEntity requireById(Long id) {
        PackagePlanEntity entity = planMapper.selectById(id);
        if (entity == null) {
            throw BusinessException.notFound("套餐不存在");
        }
        return entity;
    }

    // entity → VO：同名字段直接拷，避免几十行手工赋值漏字段
    private PlanVO toVO(PackagePlanEntity entity) {
        PlanVO vo = new PlanVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
