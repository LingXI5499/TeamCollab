package com.teamcollab.service.billing;

import com.teamcollab.dto.PlanCreateDTO;
import com.teamcollab.dto.PlanPriceDTO;
import com.teamcollab.dto.PlanUpdateDTO;
import com.teamcollab.vo.PlanVO;

import java.util.List;

// 套餐服务。平台域用：列表、新建、改权益、改价（版本化）。
// 版本化的意义：改价不覆盖历史，已签合同的订单仍按自己的 plan_version 履约，
// 事后对账能还原"当时卖的是什么价、什么权益"。
public interface PlanService {

    // 每个套餐编码的最新版本，前端套餐卡片用
    List<PlanVO> listLatest();

    PlanVO detail(Long id);

    PlanVO create(PlanCreateDTO dto);

    // 只改权益，不动价格与版本
    PlanVO update(Long id, PlanUpdateDTO dto);

    // 改价：复制当前版本生成 plan_version + 1 的新记录，旧版本下架
    PlanVO changePrice(Long id, PlanPriceDTO dto);

    // 下单时取在售版本；取不到说明套餐下架或编码错误，直接 400
    PlanVO requireOnSale(String planCode);
}
