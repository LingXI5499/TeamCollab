package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.DictItemMapper;
import com.teamtask.mapper.DictTypeMapper;
import com.teamtask.pojo.dto.DictItemRequest;
import com.teamtask.pojo.dto.DictTypeRequest;
import com.teamtask.pojo.entity.DictItem;
import com.teamtask.pojo.entity.DictType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DictService {

    private final DictTypeMapper typeMapper;
    private final DictItemMapper itemMapper;
    private final PermissionService permissionService;
    private final TenantGuard tenantGuard;

    public List<DictType> types() {
        return typeMapper.selectList(new LambdaQueryWrapper<DictType>().orderByAsc(DictType::getId));
    }

    public DictType createType(DictTypeRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Long exists = typeMapper.selectCount(new LambdaQueryWrapper<DictType>()
                .eq(DictType::getCode, request.getCode()));
        if (exists != null && exists > 0) {
            throw new BusinessException(ResultCode.DUPLICATE, "字典编码已存在");
        }
        DictType type = new DictType();
        type.setCode(request.getCode().toUpperCase());
        type.setName(request.getName());
        type.setSystemFlag(false);
        typeMapper.insert(type);
        return type;
    }

    public DictType updateType(Long id, DictTypeRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        DictType type = typeMapper.selectById(id);
        if (type == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        type.setName(request.getName());
        typeMapper.updateById(type);
        return type;
    }

    public void deleteType(Long id) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        DictType type = typeMapper.selectById(id);
        if (type == null) {
            return;
        }
        if (Boolean.TRUE.equals(type.getSystemFlag())) {
            throw new BusinessException(ResultCode.STATUS_INVALID, "系统字典不能删除");
        }
        itemMapper.delete(new LambdaQueryWrapper<DictItem>().eq(DictItem::getTypeId, id));
        typeMapper.deleteById(id);
    }

    public List<DictItem> items(Long typeId, String code) {
        Long resolvedTypeId = typeId;
        if (resolvedTypeId == null && code != null) {
            DictType type = typeMapper.selectOne(new LambdaQueryWrapper<DictType>()
                    .eq(DictType::getCode, code).last("LIMIT 1"));
            resolvedTypeId = type == null ? null : type.getId();
        }
        if (resolvedTypeId == null) {
            return List.of();
        }
        return itemMapper.selectList(new LambdaQueryWrapper<DictItem>()
                .eq(DictItem::getTypeId, resolvedTypeId)
                .orderByAsc(DictItem::getSort).orderByAsc(DictItem::getId));
    }

    public DictItem createItem(DictItemRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        DictItem item = new DictItem();
        item.setTypeId(request.getTypeId());
        item.setLabel(request.getLabel());
        item.setValue(request.getValue());
        item.setSort(request.getSort() == null ? 0 : request.getSort());
        item.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        itemMapper.insert(item);
        return item;
    }

    public DictItem updateItem(Long id, DictItemRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        DictItem item = itemMapper.selectById(id);
        if (item == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        item.setLabel(request.getLabel());
        item.setValue(request.getValue());
        item.setSort(request.getSort() == null ? 0 : request.getSort());
        item.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        itemMapper.updateById(item);
        return item;
    }

    public void deleteItem(Long id) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        itemMapper.deleteById(id);
    }
}
