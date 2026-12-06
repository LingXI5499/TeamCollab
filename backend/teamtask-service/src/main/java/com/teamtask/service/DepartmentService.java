package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.DepartmentMapper;
import com.teamtask.mapper.TenantUserMapper;
import com.teamtask.pojo.dto.DepartmentRequest;
import com.teamtask.pojo.entity.Department;
import com.teamtask.pojo.entity.TenantUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DepartmentService {

    private final DepartmentMapper departmentMapper;
    private final TenantUserMapper userMapper;
    private final PermissionService permissionService;
    private final TenantGuard tenantGuard;

    public List<Department> list() {
        return departmentMapper.selectList(new LambdaQueryWrapper<Department>()
                .orderByAsc(Department::getSort).orderByAsc(Department::getId));
    }

    public Department create(DepartmentRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Department department = new Department();
        department.setName(request.getName());
        department.setParentId(request.getParentId());
        department.setSort(request.getSort() == null ? 0 : request.getSort());
        departmentMapper.insert(department);
        return department;
    }

    public Department update(Long id, DepartmentRequest request) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Department department = departmentMapper.selectById(id);
        if (department == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        department.setName(request.getName());
        department.setParentId(request.getParentId());
        department.setSort(request.getSort() == null ? 0 : request.getSort());
        departmentMapper.updateById(department);
        return department;
    }

    public void delete(Long id) {
        permissionService.requireTenantAdmin();
        tenantGuard.requireWritable();
        Long members = userMapper.selectCount(new LambdaQueryWrapper<TenantUser>()
                .eq(TenantUser::getDepartmentId, id));
        if (members != null && members > 0) {
            throw new BusinessException(ResultCode.STATUS_INVALID, "部门下还有成员，不能删除");
        }
        departmentMapper.deleteById(id);
    }
}
