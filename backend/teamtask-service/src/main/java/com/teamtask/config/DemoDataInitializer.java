package com.teamtask.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 演示资料文件初始化：数据库种子只记录文件元数据，这里确保磁盘上有可下载的示例文件。
 */
@Slf4j
@Component
public class DemoDataInitializer implements ApplicationRunner {

    @Value("${teamtask.storage.path:./storage}")
    private String storagePath;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        Map<String, String> files = new LinkedHashMap<>();
        files.put("demo/oa/requirements.md", """
                # 企业协同办公平台 需求规格说明书

                ## 目标
                为多租户团队提供项目、任务、看板、群聊与资料库的一体化协作能力。

                ## 核心范围
                - 租户与成员：部门、岗位、邀请、席位。
                - 项目：自定义项目类型，创建时自动生成项目群与资料库。
                - 任务：未开始、进行中、逾期、结束、归档。
                - 看板：日、周、月、季度、年五种视图。
                - 协作：项目群聊、文件资料、过程性总结。
                """);
        files.put("demo/oa/architecture.md", """
                # 系统架构说明

                - 后端：Spring Boot 3 + MyBatis-Plus + MySQL 8 + Redis + WebSocket。
                - 前端：Vue 3 + Element Plus。
                - 小程序：uni-app（Vue 3）。
                - 多租户：共享库 + tenant_id 行级隔离，MyBatis-Plus 租户拦截器自动拼接条件。
                - 实时消息：REST 发送消息，WebSocket 下行推送。
                """);
        files.put("demo/oa/design-spec.md", """
                # 界面设计规范

                - 主色：#2563eb，辅助色：#0f172a、#64748b。
                - 卡片圆角 12px，页面留白 24px。
                - 状态色：未开始 #94a3b8，进行中 #2563eb，逾期 #dc2626，结束 #16a34a，归档 #64748b。
                """);
        files.put("demo/crm/requirements.md", """
                # CRM 需求说明

                覆盖线索、客户、跟进记录、商机、合同与回款。
                首期重点：客户档案、跟进记录、商机漏斗看板、移动端客户查询。
                """);
        files.put("demo/crm/test-cases.md", """
                # 首期测试用例

                | 编号 | 场景 | 预期 |
                | --- | --- | --- |
                | TC-01 | 销售只能看到自己负责的客户 | 数据权限生效 |
                | TC-02 | 商机阶段从初步接洽推进到方案报价 | 阶段与金额正确 |
                | TC-03 | 客户跟进记录新增 | 列表实时刷新 |
                """);
        files.put("demo/inspect/research.md", """
                # 现场调研纪要

                巡检现场存在弱网、照片上传失败、点位编号不统一等问题。
                建议优先验证离线缓存、断点续传、照片压缩与水印。
                """);
        files.put("demo/inspect/prototype.md", """
                # 移动端原型说明

                - 首页：今日巡检任务、待办数量、异常上报入口。
                - 任务详情：点位列表、巡检项、拍照上传、提交。
                - 我的：历史巡检、离线数据、消息。
                """);
        files.put("demo/data/model.md", """
                # 数据模型设计

                - ODS：原始数据层，保留源系统结构。
                - DWD：明细数据层，统一编码与口径。
                - DWS：汇总数据层，按主题聚合。
                - ADS：应用数据层，面向报表与大屏。
                """);
        files.put("demo/data/uat.md", """
                # UAT 验收记录

                业务方已完成 48 个指标口径核对，报表数据与源系统一致。
                遗留问题：2 个历史数据质量问题，转二期治理。
                """);
        files.put("demo/web/design.md", """
                # 官网设计说明

                采用品牌蓝为主色，突出产品能力、客户案例与招聘信息。
                移动端优先，首屏加载控制在 2 秒以内。
                """);
        files.put("demo/web/release.md", """
                # 上线发布记录

                - 完成旧站内容迁移。
                - 完成域名切换与 HTTPS 配置。
                - 接入访问统计与埋点。
                """);

        Path root = Paths.get(storagePath).toAbsolutePath().normalize();
        for (Map.Entry<String, String> entry : files.entrySet()) {
            Path path = root.resolve(entry.getKey()).normalize();
            if (!path.startsWith(root)) {
                continue;
            }
            if (Files.notExists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, entry.getValue(), StandardCharsets.UTF_8);
            }
        }
        log.info("演示资料文件目录：{}", root);
    }
}
