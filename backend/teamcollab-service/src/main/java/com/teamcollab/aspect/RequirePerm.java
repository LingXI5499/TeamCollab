package com.teamcollab.aspect;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口权限声明。
 *
 * <pre>
 * &#64;RequirePerm("project:task:verify")
 * &#64;PostMapping("/api/tasks/{id}/verification")
 * public void verify(&#64;PathVariable Long id) { ... }
 *
 * // 满足任一即可
 * &#64;RequirePerm(value = {"team:billing:view", "platform:order:view"}, logical = RequirePerm.Logical.OR)
 * </pre>
 * <p>
 * 与前端的关系：前端用 {@code v-perm} 隐藏按钮只是体验，
 * <b>真正的拦截在这里</b>。绕过前端直接调接口一定被这里挡住。
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequirePerm {

    /** 权限码，形如 {@code project:task:verify}，与 permission.perm_code 一致 */
    String[] value();

    /** 多个权限码之间的关系，默认全部满足 */
    Logical logical() default Logical.AND;

    enum Logical {
        /** 必须全部拥有 */
        AND,
        /** 拥有任意一个即可 */
        OR
    }
}
