package com.teamcollab.result;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 统一分页响应。
 * <p>
 * 口径固定为 {@code { page, size, total, items }}，见 docs/api-design.md §1。
 * 请求侧用 {@code page}（从 1 开始）/ {@code size}（上限 100），由 MyBatis-Plus 的
 * {@code PaginationInnerInterceptor} 兜住上限。
 */
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 当前页，从 1 开始 */
    private long page;

    /** 每页条数 */
    private long size;

    /** 总条数 */
    private long total;

    /** 当前页数据 */
    private List<T> items;

    public PageResult() {
    }

    public PageResult(long page, long size, long total, List<T> items) {
        this.page = page;
        this.size = size;
        this.total = total;
        this.items = items == null ? Collections.emptyList() : items;
    }

    public static <T> PageResult<T> empty(long page, long size) {
        return new PageResult<>(page, size, 0L, Collections.emptyList());
    }

    public static <T> PageResult<T> of(long page, long size, long total, List<T> items) {
        return new PageResult<>(page, size, total, items);
    }

    /** 总页数，前端偶尔要用，不算冗余字段 */
    public long getPages() {
        return size <= 0 ? 0 : (total + size - 1) / size;
    }

    public long getPage() {
        return page;
    }

    public void setPage(long page) {
        this.page = page;
    }

    public long getSize() {
        return size;
    }

    public void setSize(long size) {
        this.size = size;
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public List<T> getItems() {
        return items;
    }

    public void setItems(List<T> items) {
        this.items = items;
    }
}
