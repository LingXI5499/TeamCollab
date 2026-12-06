package com.teamcollab.controller.project;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.PhaseAcceptDTO;
import com.teamcollab.dto.PhaseCreateDTO;
import com.teamcollab.service.project.PhaseService;
import com.teamcollab.vo.PhaseVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 项目阶段接口，路径与 docs/api-design.md §4.2 对齐
@RestController
@RequestMapping("/api")
public class PhaseController {

    private final PhaseService phaseService;

    public PhaseController(PhaseService phaseService) {
        this.phaseService = phaseService;
    }

    // 阶段列表，带任务数与完成数
    @RequirePerm("project:view")
    @GetMapping("/projects/{id}/phases")
    public List<PhaseVO> listPhases(@PathVariable("id") Long id) {
        return phaseService.listPhases(id);
    }

    // 新建阶段，指定阶段负责人
    @RequirePerm("project:phase:manage")
    @PostMapping("/projects/{id}/phases")
    public void createPhase(@PathVariable("id") Long id,
                            @Valid @RequestBody PhaseCreateDTO dto) {
        phaseService.createPhase(id, dto);
    }

    // 提交阶段验收
    @RequirePerm("project:phase:manage")
    @PostMapping("/phases/{id}/submit")
    public void submitPhase(@PathVariable("id") Long id) {
        phaseService.submitPhase(id);
    }

    // 验收通过或驳回，不可自验
    @RequirePerm("project:phase:accept")
    @PostMapping("/phases/{id}/accept")
    public void acceptPhase(@PathVariable("id") Long id,
                            @Valid @RequestBody PhaseAcceptDTO dto) {
        phaseService.acceptPhase(id, dto);
    }

    // 生成阶段复盘文档，幂等
    @RequirePerm("project:phase:manage")
    @PostMapping("/phases/{id}/retrospective")
    public Long generateRetrospective(@PathVariable("id") Long id) {
        return phaseService.generateRetrospective(id);
    }
}
