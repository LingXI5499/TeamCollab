package com.teamcollab.websocket;

import java.io.Serializable;

// 握手阶段解析出来的连接身份。
// WS 没有 HTTP 的过滤器链，JWT 只能在这里解析一次，后续所有帧都靠这个对象判断身份，
// 不再每次帧都验签（帧频率远高于请求）。
public class WsPrincipal implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Long tenantId;
    private final Long memberId;
    private final Long principalId;
    private final String principalType;
    private final String userName;

    public WsPrincipal(Long tenantId, Long memberId, Long principalId,
                       String principalType, String userName) {
        this.tenantId = tenantId;
        this.memberId = memberId;
        this.principalId = principalId;
        this.principalType = principalType;
        this.userName = userName;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public Long getMemberId() {
        return memberId;
    }

    public Long getPrincipalId() {
        return principalId;
    }

    public String getPrincipalType() {
        return principalType;
    }

    public String getUserName() {
        return userName;
    }

    public boolean isPlatformAdmin() {
        return "PLATFORM_ADMIN".equals(principalType);
    }
}
