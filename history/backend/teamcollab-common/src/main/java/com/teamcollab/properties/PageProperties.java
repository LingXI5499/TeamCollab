package com.teamcollab.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 分页配置。
 *
 * <pre>
 * teamcollab:
 *   page:
 *     max-size: 100
 * </pre>
 * <p>
 * 上限由 {@code PaginationInnerInterceptor} 强制，前端传 {@code size=99999} 也只会返回 100 条。
 * 不设上限的后果：恶意或误传的大 size 会一次拉全表，打爆内存与带宽。
 */
@ConfigurationProperties(prefix = "teamcollab.page")
public class PageProperties {

    /** 单页最大条数 */
    private long maxSize = 100L;

    public long getMaxSize() {
        return maxSize;
    }

    public void setMaxSize(long maxSize) {
        this.maxSize = maxSize;
    }
}
