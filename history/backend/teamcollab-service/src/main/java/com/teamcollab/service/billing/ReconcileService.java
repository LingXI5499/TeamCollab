package com.teamcollab.service.billing;

import com.teamcollab.dto.ReconDiffResolveDTO;
import com.teamcollab.dto.ReconcileImportDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.vo.ReconDiffVO;

// 对账服务。
// 流程：导入渠道账单 → 与本地订单/退款逐笔比对 → 差异入池 → 人工处理。
// 三条原则：
//   1) 只比对、不改单：发现差异入池，绝不在对账里直接改订单金额
//   2) 差异处理必须写说明与处理人
//   3) 同一笔流水同一类差异只入池一次，重复对账不会刷出一堆重复行
public interface ReconcileService {

    // 导入并比对，返回本次新入池的差异条数
    int importAndCompare(ReconcileImportDTO dto);

    PageResult<ReconDiffVO> listDiffs(String status, String channel, int page, int size);

    // 处理差异：RESOLVED 已核实 / IGNORED 判定无需处理
    void resolveDiff(Long id, ReconDiffResolveDTO dto);

    // 未处理的差异数，平台看板红点用
    long countOpen();
}
