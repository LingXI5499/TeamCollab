package com.teamcollab.mapper.notification;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 收件人解析。只读查询 tenant_member，用于把"发给租户管理员"这类策略翻译成具体成员 ID。
//
// 为什么放在 notification 模块：通知必须知道"发给谁"，而收件人来自成员表；
// 这是本模块对 tenant 模块唯一的<b>只读</b>接触点。
// 线 2 交付 TenantService 后，这里的方法应改为调用 TenantService，避免长期直连他人表。
public interface NotificationRecipientMapper {

    // 租户组长与管理员：订单、账单、催收这类"需要有人负责"的通知发给他们
    @InterceptorIgnore(tenantLine = "true")
    List<Long> selectTenantAdminIds(@Param("tenantId") Long tenantId);

    // 全租户在册成员：公告类通知用
    @InterceptorIgnore(tenantLine = "true")
    List<Long> selectActiveMemberIds(@Param("tenantId") Long tenantId);

    // 单个成员的邮箱与手机号，邮件/短信渠道用（当前只做记录，不真实外发）
    @InterceptorIgnore(tenantLine = "true")
    NotificationRecipientMapper.Contact selectContact(@Param("memberId") Long memberId);

    // 联系方式投影：只取外发需要的两个字段，不把整行成员数据带出来
    class Contact {
        private String email;
        private String phone;

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getPhone() {
            return phone;
        }

        public void setPhone(String phone) {
            this.phone = phone;
        }
    }
}
