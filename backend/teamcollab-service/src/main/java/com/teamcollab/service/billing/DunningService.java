package com.teamcollab.service.billing;

import com.teamcollab.dto.DunningPatchDTO;
import com.teamcollab.pojo.entity.SubscriptionOrderEntity;
import com.teamcollab.result.PageResult;
import com.teamcollab.vo.DunningTaskVO;

// 催收服务。
// 阶段与触发时点（相对服务期结束日 period_end）：
//   T7 / T3 / T1  到期前 7 / 3 / 1 天提醒
//   O1 / O7       逾期 1 / 7 天提醒
//   SUSPEND       逾期 8 天仍未付款，停服
// 同一订单同一阶段只催一次（uk_order_stage），重复扫描不会二次打扰客户。
public interface DunningService {

    PageResult<DunningTaskVO> list(Long tenantId, String status, String stage, int page, int size);

    // 立即催一次（运营手工触发）
    void remind(Long id);

    // 跳过 / 恢复
    void patch(Long id, DunningPatchDTO dto);

    // 订单支付成功后生成整条催收链（幂等：已存在的阶段会被唯一键挡掉）
    void createTasksForOrder(SubscriptionOrderEntity order);

    // 客户付款或退款后，该订单的所有催收任务结束
    void markDoneByOrder(String orderNo);

    // 扫描到期任务并执行，返回处理条数；由 DunningScanJob 每分钟调用
    int scanDue();
}
