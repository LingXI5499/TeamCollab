package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.enums.ChannelType;
import com.teamtask.common.enums.MemberRole;
import com.teamtask.common.enums.SubscriptionStatus;
import com.teamtask.common.enums.TenantStatus;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.PageResult;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.ChatChannelMapper;
import com.teamtask.mapper.ChatChannelMemberMapper;
import com.teamtask.mapper.DepartmentMapper;
import com.teamtask.mapper.DictItemMapper;
import com.teamtask.mapper.DictTypeMapper;
import com.teamtask.mapper.PositionMapper;
import com.teamtask.mapper.ProjectMapper;
import com.teamtask.mapper.TenantMapper;
import com.teamtask.mapper.TenantPackageMapper;
import com.teamtask.mapper.TenantSubscriptionMapper;
import com.teamtask.mapper.TenantUserMapper;
import com.teamtask.pojo.dto.TenantCreateRequest;
import com.teamtask.pojo.dto.TenantUpdateRequest;
import com.teamtask.pojo.entity.ChatChannel;
import com.teamtask.pojo.entity.ChatChannelMember;
import com.teamtask.pojo.entity.Department;
import com.teamtask.pojo.entity.DictItem;
import com.teamtask.pojo.entity.DictType;
import com.teamtask.pojo.entity.Position;
import com.teamtask.pojo.entity.Tenant;
import com.teamtask.pojo.entity.TenantPackage;
import com.teamtask.pojo.entity.TenantSubscription;
import com.teamtask.pojo.entity.TenantUser;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PlatformTenantService {

    private final TenantMapper tenantMapper;
    private final TenantUserMapper tenantUserMapper;
    private final TenantPackageMapper packageMapper;
    private final TenantSubscriptionMapper subscriptionMapper;
    private final ChatChannelMapper chatChannelMapper;
    private final ChatChannelMemberMapper chatChannelMemberMapper;
    private final DepartmentMapper departmentMapper;
    private final PositionMapper positionMapper;
    private final DictTypeMapper dictTypeMapper;
    private final DictItemMapper dictItemMapper;
    private final ProjectMapper projectMapper;
    private final PasswordEncoder passwordEncoder;

    @Value("${teamtask.trial.days:7}")
    private int trialDays;
    @Value("${teamtask.trial.seat-limit:5}")
    private int trialSeatLimit;
    @Value("${teamtask.trial.project-limit:3}")
    private int trialProjectLimit;

    public PageResult<Tenant> page(String keyword, String status, long page, long size) {
        return TenantContext.ignore(() -> {
            Page<Tenant> p = new Page<>(page, size);
            LambdaQueryWrapper<Tenant> wrapper = new LambdaQueryWrapper<>();
            if (StringUtils.hasText(keyword)) {
                wrapper.and(w -> w.like(Tenant::getName, keyword)
                        .or().like(Tenant::getCode, keyword)
                        .or().like(Tenant::getContactName, keyword));
            }
            if (StringUtils.hasText(status)) {
                wrapper.eq(Tenant::getStatus, TenantStatus.valueOf(status));
            }
            wrapper.orderByDesc(Tenant::getId);
            tenantMapper.selectPage(p, wrapper);
            p.getRecords().forEach(this::fillTenant);
            return new PageResult<>(p.getTotal(), p.getRecords());
        });
    }

    public Map<String, Object> detail(Long id) {
        return TenantContext.ignore(() -> {
            Tenant tenant = tenantMapper.selectById(id);
            if (tenant == null) {
                throw new BusinessException(ResultCode.NOT_FOUND);
            }
            fillTenant(tenant);
            TenantSubscription subscription = subscriptionMapper.selectOne(
                    new LambdaQueryWrapper<TenantSubscription>()
                            .eq(TenantSubscription::getTenantId, id)
                            .orderByDesc(TenantSubscription::getId)
                            .last("LIMIT 1"));
            TenantPackage pkg = subscription == null || subscription.getPackageId() == null
                    ? null : packageMapper.selectById(subscription.getPackageId());
            TenantUser owner = tenant.getOwnerUserId() == null ? null : tenantUserMapper.selectById(tenant.getOwnerUserId());
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("tenant", tenant);
            map.put("subscription", subscription);
            map.put("package", pkg);
            map.put("owner", owner);
            map.put("memberCount", tenant.getMemberCount());
            map.put("projectCount", tenant.getProjectCount());
            return map;
        });
    }

    @Transactional(rollbackFor = Exception.class)
    public Tenant create(TenantCreateRequest request) {
        return TenantContext.ignore(() -> {
            Long exists = tenantMapper.selectCount(new LambdaQueryWrapper<Tenant>()
                    .eq(Tenant::getCode, request.getCode()));
            if (exists != null && exists > 0) {
                throw new BusinessException(ResultCode.DUPLICATE, "租户编码已存在");
            }
            LocalDateTime now = LocalDateTime.now();
            Tenant tenant = new Tenant();
            tenant.setCode(request.getCode().toUpperCase());
            tenant.setName(request.getName());
            tenant.setContactName(request.getContactName());
            tenant.setStatus(TenantStatus.TRIAL);
            tenant.setTrialStartAt(now);
            tenant.setTrialEndAt(now.plusDays(trialDays));
            tenant.setSeatLimit(trialSeatLimit);
            tenant.setProjectLimit(trialProjectLimit);
            tenant.setStorageLimitMb(1024);
            tenant.setRemark(request.getRemark());
            tenantMapper.insert(tenant);

            TenantUser owner = new TenantUser();
            owner.setTenantId(tenant.getId());
            owner.setUsername(request.getOwnerUsername());
            owner.setPasswordHash(passwordEncoder.encode(request.getOwnerPassword()));
            owner.setNickname(StringUtils.hasText(request.getOwnerNickname())
                    ? request.getOwnerNickname() : request.getOwnerUsername());
            owner.setRole(MemberRole.OWNER);
            owner.setStatus(1);
            tenantUserMapper.insert(owner);

            tenant.setOwnerUserId(owner.getId());
            tenantMapper.updateById(tenant);

            TenantPackage trialPackage = packageMapper.selectOne(new LambdaQueryWrapper<TenantPackage>()
                    .eq(TenantPackage::getCode, "TRIAL").last("LIMIT 1"));
            TenantSubscription subscription = new TenantSubscription();
            subscription.setTenantId(tenant.getId());
            subscription.setPackageId(trialPackage == null ? null : trialPackage.getId());
            subscription.setStatus(SubscriptionStatus.TRIAL);
            subscription.setStartAt(now);
            subscription.setEndAt(now.plusDays(trialDays));
            subscription.setSeatLimit(trialSeatLimit);
            subscription.setProjectLimit(trialProjectLimit);
            subscriptionMapper.insert(subscription);

            ChatChannel channel = new ChatChannel();
            channel.setTenantId(tenant.getId());
            channel.setType(ChannelType.TENANT);
            channel.setName(tenant.getName() + "全员群");
            chatChannelMapper.insert(channel);
            ChatChannelMember member = new ChatChannelMember();
            member.setTenantId(tenant.getId());
            member.setChannelId(channel.getId());
            member.setUserId(owner.getId());
            member.setLastReadAt(now);
            chatChannelMemberMapper.insert(member);

            initDefaults(tenant.getId());
            return tenant;
        });
    }

    public Tenant update(Long id, TenantUpdateRequest request) {
        return TenantContext.ignore(() -> {
            Tenant tenant = tenantMapper.selectById(id);
            if (tenant == null) {
                throw new BusinessException(ResultCode.NOT_FOUND);
            }
            if (StringUtils.hasText(request.getName())) {
                tenant.setName(request.getName());
            }
            if (request.getContactName() != null) {
                tenant.setContactName(request.getContactName());
            }
            if (request.getStatus() != null) {
                tenant.setStatus(request.getStatus());
            }
            if (request.getSeatLimit() != null) {
                tenant.setSeatLimit(request.getSeatLimit());
            }
            if (request.getProjectLimit() != null) {
                tenant.setProjectLimit(request.getProjectLimit());
            }
            if (request.getRemark() != null) {
                tenant.setRemark(request.getRemark());
            }
            tenantMapper.updateById(tenant);
            return tenant;
        });
    }

    public void updateStatus(Long id, TenantStatus status) {
        TenantContext.ignore(() -> {
            Tenant tenant = tenantMapper.selectById(id);
            if (tenant == null) {
                throw new BusinessException(ResultCode.NOT_FOUND);
            }
            tenant.setStatus(status);
            tenantMapper.updateById(tenant);
        });
    }

    private void fillTenant(Tenant tenant) {
        TenantSubscription subscription = subscriptionMapper.selectOne(
                new LambdaQueryWrapper<TenantSubscription>()
                        .eq(TenantSubscription::getTenantId, tenant.getId())
                        .in(TenantSubscription::getStatus, SubscriptionStatus.TRIAL, SubscriptionStatus.ACTIVE)
                        .orderByDesc(TenantSubscription::getId)
                        .last("LIMIT 1"));
        if (subscription != null) {
            tenant.setSubscriptionEndAt(subscription.getEndAt());
            TenantPackage pkg = subscription.getPackageId() == null
                    ? null : packageMapper.selectById(subscription.getPackageId());
            tenant.setPackageName(pkg == null ? null : pkg.getName());
        }
        tenant.setMemberCount(tenantUserMapper.selectCount(new LambdaQueryWrapper<TenantUser>()
                .eq(TenantUser::getTenantId, tenant.getId())));
        tenant.setProjectCount(projectMapper.selectCount(new LambdaQueryWrapper<com.teamtask.pojo.entity.Project>()
                .eq(com.teamtask.pojo.entity.Project::getTenantId, tenant.getId())));
        if (tenant.getOwnerUserId() != null) {
            TenantUser owner = tenantUserMapper.selectById(tenant.getOwnerUserId());
            tenant.setOwnerName(owner == null ? null : owner.getNickname());
        }
    }

    private void initDefaults(Long tenantId) {
        List<String[]> depts = List.of(
                new String[]{"总经办", "1"}, new String[]{"产品部", "2"},
                new String[]{"研发部", "3"}, new String[]{"测试部", "4"}
        );
        for (String[] dept : depts) {
            Department department = new Department();
            department.setTenantId(tenantId);
            department.setName(dept[0]);
            department.setSort(Integer.parseInt(dept[1]));
            departmentMapper.insert(department);
        }
        List<String[]> positions = List.of(
                new String[]{"项目经理", "1"}, new String[]{"产品经理", "2"},
                new String[]{"开发工程师", "3"}, new String[]{"测试工程师", "4"}
        );
        for (String[] position : positions) {
            Position p = new Position();
            p.setTenantId(tenantId);
            p.setName(position[0]);
            p.setSort(Integer.parseInt(position[1]));
            positionMapper.insert(p);
        }
        createDict(tenantId, "PROJECT_TYPE", "项目类型",
                List.of(new String[]{"软件项目", "SOFTWARE"}, new String[]{"工程项目", "ENGINEERING"},
                        new String[]{"市场活动", "MARKETING"}, new String[]{"内部管理", "INTERNAL"}));
        createDict(tenantId, "TASK_PRIORITY", "任务优先级",
                List.of(new String[]{"高", "HIGH"}, new String[]{"中", "MEDIUM"}, new String[]{"低", "LOW"}));
        createDict(tenantId, "PROJECT_ROLE", "项目角色",
                List.of(new String[]{"项目经理", "PM"}, new String[]{"产品经理", "PO"},
                        new String[]{"开发", "DEV"}, new String[]{"测试", "QA"}, new String[]{"实施", "IMP"}));
    }

    private void createDict(Long tenantId, String code, String name, List<String[]> items) {
        DictType type = new DictType();
        type.setTenantId(tenantId);
        type.setCode(code);
        type.setName(name);
        type.setSystemFlag(true);
        dictTypeMapper.insert(type);
        for (int i = 0; i < items.size(); i++) {
            DictItem item = new DictItem();
            item.setTenantId(tenantId);
            item.setTypeId(type.getId());
            item.setLabel(items.get(i)[0]);
            item.setValue(items.get(i)[1]);
            item.setSort(i + 1);
            item.setStatus(1);
            dictItemMapper.insert(item);
        }
    }
}
