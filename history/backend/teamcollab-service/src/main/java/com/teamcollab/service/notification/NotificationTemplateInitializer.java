package com.teamcollab.service.notification;

import com.teamcollab.mapper.notification.NotificationTemplateMapper;
import com.teamcollab.pojo.entity.NotificationTemplateEntity;
import com.teamcollab.utils.IdGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

// 默认通知模板初始化。
// 为什么用代码初始化而不是写进 seed：模板属于本模块的运行期配置，
// 上线后由超管在"通知模板"页面维护；代码只保证"开箱有可用模板"，
// 否则第一条支付成功通知就会因为模板缺失而进死信。
// 幂等：已存在同 (template_code, channel) 就跳过，不会覆盖运营改过的文案。
@Component
public class NotificationTemplateInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(NotificationTemplateInitializer.class);

    private final NotificationTemplateMapper templateMapper;
    private final IdGenerator idGenerator;

    public NotificationTemplateInitializer(NotificationTemplateMapper templateMapper, IdGenerator idGenerator) {
        this.templateMapper = templateMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            ensure("ORDER_PAID", "支付成功通知", "BILLING",
                    "支付成功",
                    "订单 ${orderNo} 已支付 ${amount} 元，套餐 ${planCode}，服务期至 ${periodEnd}。");
            ensure("REFUND_APPLIED", "退款申请已提交", "BILLING",
                    "退款申请已提交",
                    "退款单 ${refundNo}（订单 ${orderNo}）已提交，应退金额 ${amount} 元，等待客服初审。");
            ensure("REFUND_DONE", "退款完成通知", "BILLING",
                    "退款已完成",
                    "退款单 ${refundNo} 已完成，退款金额 ${amount} 元，将按原路退回，请留意到账信息。");
            ensure("DUNNING_REMIND", "续费提醒", "BILLING",
                    "服务到期提醒",
                    "订单 ${orderNo} 处于 ${stage} 提醒阶段：服务即将到期或已逾期，请及时续费，避免影响团队使用。");
            ensure("DUNNING_SUSPEND", "停服通知", "BILLING",
                    "团队服务已暂停",
                    "订单 ${orderNo} 逾期未付款，团队服务已暂停。完成支付后将立即恢复，如有疑问请联系客服。");
            ensure("EXPORT_READY", "导出完成通知", "TEAM",
                    "导出已完成",
                    "导出任务 ${taskNo} 已完成，共 ${rowCount} 行。请到导出中心下载，文件保留 7 天。");
        } catch (Exception e) {
            // 数据库还没建表时不要让应用起不来，只提示
            log.warn("通知模板初始化跳过：{}", e.getMessage());
        }
    }

    private void ensure(String code, String name, String scene, String titleTpl, String contentTpl) {
        NotificationTemplateEntity existing = templateMapper.selectByCodeAndChannel(code, "IN_APP");
        if (existing != null) {
            return;
        }
        NotificationTemplateEntity template = new NotificationTemplateEntity();
        template.setId(idGenerator.nextId());
        template.setTemplateCode(code);
        template.setTemplateName(name);
        template.setScene(scene);
        template.setChannel("IN_APP");
        template.setTitleTpl(titleTpl);
        template.setContentTpl(contentTpl);
        template.setVariablesJson("{\"orderNo\":\"订单号\",\"amount\":\"金额\",\"periodEnd\":\"服务期结束日\",\"stage\":\"催收阶段\"}");
        template.setStatus(1);
        templateMapper.insert(template);
        log.info("已初始化通知模板 {}", code);
    }
}
