package com.teamtask.service;

import com.teamtask.common.context.LoginUser;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.context.UserContext;
import com.teamtask.mapper.OperationLogMapper;
import com.teamtask.pojo.entity.OperationLog;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OperationLogService {

    private final OperationLogMapper operationLogMapper;

    public void log(String module, String action, String target, String detail) {
        LoginUser user = UserContext.get();
        OperationLog log = new OperationLog();
        log.setTenantId(TenantContext.getTenantId());
        log.setUserId(user == null ? null : user.getUserId());
        log.setUserType(user == null || user.getUserType() == null ? null : user.getUserType().name());
        log.setUsername(user == null ? null : user.getUsername());
        log.setModule(module);
        log.setAction(action);
        log.setTarget(target);
        log.setDetail(detail);
        TenantContext.ignore(() -> operationLogMapper.insert(log));
    }
}
