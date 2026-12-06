package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.TenantPackageMapper;
import com.teamtask.pojo.dto.PackageRequest;
import com.teamtask.pojo.entity.TenantPackage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PlatformPackageService {

    private final TenantPackageMapper packageMapper;

    public List<TenantPackage> list() {
        return packageMapper.selectList(new LambdaQueryWrapper<TenantPackage>()
                .orderByAsc(TenantPackage::getSort));
    }

    public TenantPackage create(PackageRequest request) {
        Long exists = packageMapper.selectCount(new LambdaQueryWrapper<TenantPackage>()
                .eq(TenantPackage::getCode, request.getCode()));
        if (exists != null && exists > 0) {
            throw new BusinessException(ResultCode.DUPLICATE, "套餐编码已存在");
        }
        TenantPackage pkg = new TenantPackage();
        copy(request, pkg);
        packageMapper.insert(pkg);
        return pkg;
    }

    public TenantPackage update(Long id, PackageRequest request) {
        TenantPackage pkg = packageMapper.selectById(id);
        if (pkg == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        copy(request, pkg);
        packageMapper.updateById(pkg);
        return pkg;
    }

    public void disable(Long id) {
        TenantPackage pkg = packageMapper.selectById(id);
        if (pkg == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        pkg.setStatus(0);
        packageMapper.updateById(pkg);
    }

    private void copy(PackageRequest request, TenantPackage pkg) {
        pkg.setCode(request.getCode());
        pkg.setName(request.getName());
        pkg.setPriceMonth(request.getPriceMonth());
        pkg.setPriceYear(request.getPriceYear());
        pkg.setSeatLimit(request.getSeatLimit() == null ? 5 : request.getSeatLimit());
        pkg.setProjectLimit(request.getProjectLimit() == null ? 3 : request.getProjectLimit());
        pkg.setStorageLimitMb(request.getStorageLimitMb() == null ? 1024 : request.getStorageLimitMb());
        pkg.setDescription(StringUtils.hasText(request.getDescription()) ? request.getDescription() : null);
        pkg.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        pkg.setSort(request.getSort() == null ? 0 : request.getSort());
    }
}
