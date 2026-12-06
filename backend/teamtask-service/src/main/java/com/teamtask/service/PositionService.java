package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.PositionMapper;
import com.teamtask.mapper.TenantUserMapper;
import com.teamtask.pojo.dto.PositionRequest;
import com.teamtask.pojo.entity.Position;
import com.teamtask.pojo.entity.TenantUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PositionService {

    private final PositionMapper positionMapper;
    private final TenantUserMapper userMapper;
    private final PermissionService permissionService;
    private final TenantGuard tenantGuard;

    public List<Position> list() {
        return positionMapper.selectList(new LambdaQueryWrapper<Position>()
                .orderByAsc(Position::getSort).orderByAsc(Position::getId));
    }

    public Position create(PositionRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Position position = new Position();
        position.setName(request.getName());
        position.setSort(request.getSort() == null ? 0 : request.getSort());
        positionMapper.insert(position);
        return position;
    }

    public Position update(Long id, PositionRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Position position = positionMapper.selectById(id);
        if (position == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        position.setName(request.getName());
        position.setSort(request.getSort() == null ? 0 : request.getSort());
        positionMapper.updateById(position);
        return position;
    }

    public void delete(Long id) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Long members = userMapper.selectCount(new LambdaQueryWrapper<TenantUser>()
                .eq(TenantUser::getPositionId, id));
        if (members != null && members > 0) {
            throw new BusinessException(ResultCode.STATUS_INVALID, "岗位下还有成员，不能删除");
        }
        positionMapper.deleteById(id);
    }
}
