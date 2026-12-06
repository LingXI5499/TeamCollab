package com.teamcollab.aspect;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.UserContext;
import com.teamcollab.exception.AuthException;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.security.PermissionLoader;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.aspectj.lang.JoinPoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.Set;

/**
 * {@code @RequirePerm} 的判定逻辑。
 * <p>
 * <b>懒加载权限</b>：{@link LoginUser} 里的 permissions 初始为空，第一次遇到权限注解时
 * 才调 {@link PermissionLoader} 装载并写回。好处是没有权限要求的接口（如"我的团队列表"）
 * 不必查一次权限表。
 * <p>
 * <b>顺序</b>：先判断是否登录（401），再判断是否有权限（403）。
 * 顺序反了会把"未登录"报成"无权限"，前端不会跳登录页。
 */
@Aspect
public class RequirePermAspect {

    private static final Logger log = LoggerFactory.getLogger(RequirePermAspect.class);

    private final PermissionLoader permissionLoader;

    public RequirePermAspect(PermissionLoader permissionLoader) {
        this.permissionLoader = permissionLoader;
    }

    @Before("@annotation(com.teamcollab.aspect.RequirePerm) "
            + "|| @within(com.teamcollab.aspect.RequirePerm)")
    public void check(JoinPoint joinPoint) {
        LoginUser user = UserContext.get();
        if (user == null) {
            throw AuthException.unauthorized();
        }

        RequirePerm annotation = resolve(joinPoint);
        if (annotation == null || annotation.value().length == 0) {
            return;
        }

        // 平台超管拥有 PLATFORM 全量权限，但这里不做特权放行——
        // 超管的权限由 PermissionLoader 从库里读出，规则统一，避免"超管绕过所有校验"的后门
        Set<String> permissions = ensurePermissions(user);

        String[] required = annotation.value();
        boolean allowed = annotation.logical() == RequirePerm.Logical.OR
                ? Arrays.stream(required).anyMatch(permissions::contains)
                : Arrays.stream(required).allMatch(permissions::contains);

        if (!allowed) {
            log.debug("权限不足 principal={} required={} owned={}",
                    user.getPrincipalId(), Arrays.toString(required), permissions.size());
            // 403 不区分"无权限"与"资源不存在"，避免探测
            throw BusinessException.forbidden("无权限");
        }
    }

    private Set<String> ensurePermissions(LoginUser user) {
        Set<String> permissions = user.getPermissions();
        if (permissions != null && !permissions.isEmpty()) {
            return permissions;
        }
        Set<String> loaded = permissionLoader.load(
                user.getPrincipalType(), user.getPrincipalId(), user.getTenantId());
        Set<String> safe = loaded == null ? Set.of() : loaded;
        user.setPermissions(safe);
        return safe;
    }

    /** 方法优先，方法没有注解时取类上的 */
    private RequirePerm resolve(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        RequirePerm onMethod = signature.getMethod().getAnnotation(RequirePerm.class);
        if (onMethod != null) {
            return onMethod;
        }
        return joinPoint.getTarget().getClass().getAnnotation(RequirePerm.class);
    }
}
