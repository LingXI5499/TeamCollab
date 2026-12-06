package com.teamcollab.mapper.project;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.PhaseAcceptanceEntity;
import com.teamcollab.vo.PhaseAcceptanceVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 阶段验收单数据访问
public interface PhaseAcceptanceMapper extends BaseMapper<PhaseAcceptanceEntity> {

    Integer selectMaxRound(@Param("phaseId") Long phaseId);

    List<PhaseAcceptanceVO> selectByPhase(@Param("phaseId") Long phaseId);
}
