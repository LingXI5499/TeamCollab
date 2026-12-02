package com.teamcollab.service.billing;

// 商业化域的状态与类型常量。
// 集中一处的原因：这些字符串会被 XML、Service、Controller 同时用到，
// 分散写死会出现"这边写 REFUNDING、那边写 REFUND_ING"的低级错误。
public final class BillingConstants {

    private BillingConstants() {
    }

    // ---- 订单状态 ----
    public static final String ORDER_CREATED = "CREATED";
    public static final String ORDER_PENDING = "PENDING";
    public static final String ORDER_PAID = "PAID";
    public static final String ORDER_EFFECTIVE = "EFFECTIVE";
    public static final String ORDER_REFUNDING = "REFUNDING";
    public static final String ORDER_REFUNDED = "REFUNDED";
    public static final String ORDER_CLOSED = "CLOSED";

    // ---- 订单类型 ----
    public static final String TYPE_NEW = "NEW";
    public static final String TYPE_RENEW = "RENEW";
    public static final String TYPE_SEAT_EXPAND = "SEAT_EXPAND";

    // ---- 权益授予状态 ----
    public static final String GRANT_PENDING = "PENDING";
    public static final String GRANT_GRANTED = "GRANTED";
    public static final String GRANT_RETRY = "RETRY";
    public static final String GRANT_FAILED = "FAILED";

    // ---- 退款状态 ----
    public static final String REFUND_APPLIED = "APPLIED";
    public static final String REFUND_REVIEWING = "REVIEWING";
    public static final String REFUND_APPROVED = "APPROVED";
    public static final String REFUND_REFUNDING = "REFUNDING";
    public static final String REFUND_REFUNDED = "REFUNDED";
    public static final String REFUND_REJECTED = "REJECTED";
    public static final String REFUND_FAILED = "FAILED";

    // ---- 申请人主体 ----
    public static final String APPLICANT_TENANT_MEMBER = "TENANT_MEMBER";
    public static final String APPLICANT_PLATFORM_ADMIN = "PLATFORM_ADMIN";

    // ---- 发票状态 ----
    public static final String INVOICE_PENDING = "PENDING";
    public static final String INVOICE_ISSUED = "ISSUED";
    public static final String INVOICE_RED = "RED";
    public static final String INVOICE_VOID = "VOID";

    // ---- 对账差异 ----
    public static final String DIFF_OPEN = "OPEN";
    public static final String DIFF_RESOLVED = "RESOLVED";
    public static final String DIFF_IGNORED = "IGNORED";
    public static final String DIFF_AMOUNT_MISMATCH = "AMOUNT_MISMATCH";
    public static final String DIFF_MISSING_ORDER = "MISSING_ORDER";
    public static final String DIFF_MISSING_BILL = "MISSING_BILL";
    public static final String DIFF_FEE_DIFF = "FEE_DIFF";

    // ---- 催收 ----
    public static final String DUNNING_PENDING = "PENDING";
    public static final String DUNNING_SENT = "SENT";
    public static final String DUNNING_SKIPPED = "SKIPPED";
    public static final String DUNNING_DONE = "DONE";
    public static final String STAGE_T7 = "T7";
    public static final String STAGE_T3 = "T3";
    public static final String STAGE_T1 = "T1";
    public static final String STAGE_O1 = "O1";
    public static final String STAGE_O7 = "O7";
    public static final String STAGE_SUSPEND = "SUSPEND";

    // ---- 操作主体 ----
    public static final String OPERATOR_SYSTEM = "SYSTEM";
    public static final String OPERATOR_PLATFORM_ADMIN = "PLATFORM_ADMIN";
    public static final String OPERATOR_TENANT_MEMBER = "TENANT_MEMBER";
    public static final String OPERATOR_CHANNEL = "CHANNEL";

    // ---- 通知场景（与 notification_template.scene 对齐）----
    public static final String SCENE_BILLING = "BILLING";
}
