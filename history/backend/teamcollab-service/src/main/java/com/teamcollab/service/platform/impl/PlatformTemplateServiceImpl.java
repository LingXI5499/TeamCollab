package com.teamcollab.service.platform.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.PlatformTemplateSaveDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.platform.PlatformTemplateMapper;
import com.teamcollab.pojo.entity.ProjectTemplateEntity;
import com.teamcollab.pojo.vo.PlatformTemplateVO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.platform.PlatformTemplateService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

// 平台模板版本管理实现：草稿可改，发布生成新版本，旧发布版本自动下线
@Service
public class PlatformTemplateServiceImpl implements PlatformTemplateService {

    private final PlatformTemplateMapper mapper;
    private final ObjectMapper objectMapper;

    public PlatformTemplateServiceImpl(PlatformTemplateMapper mapper, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public PageResult<PlatformTemplateVO> templates(String keyword, String publishStatus, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        long total = mapper.countTemplates(keyword, publishStatus);
        if (total == 0) {
            return PageResult.empty(safePage, safeSize);
        }
        List<PlatformTemplateVO> items = mapper.selectTemplatePage(keyword, publishStatus,
                (safePage - 1) * safeSize, safeSize);
        return PageResult.of(safePage, safeSize, total, items);
    }

    @Override
    public PlatformTemplateVO detail(Long id) {
        PlatformTemplateVO template = mapper.selectTemplateDetail(id);
        if (template == null) {
            throw BusinessException.notFound("模板不存在");
        }
        return template;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformTemplateVO createVersion(Long id) {
        ProjectTemplateEntity source = requireEntity(id);
        Integer maxVersion = mapper.selectMaxVersion(source.getTmplCode());
        ProjectTemplateEntity draft = new ProjectTemplateEntity();
        draft.setTmplCode(source.getTmplCode());
        draft.setTmplName(source.getTmplName());
        draft.setVersion((maxVersion == null ? source.getVersion() : maxVersion) + 1);
        draft.setStatus(1);
        draft.setContentJson(source.getContentJson());
        draft.setPublishStatus("DRAFT");
        draft.setPlanScope(source.getPlanScope());
        draft.setSourceVersion(source.getVersion());
        draft.setDefaultRoleTemplateCode(source.getDefaultRoleTemplateCode());
        draft.setChangelog("基于 v" + source.getVersion() + " 新建版本");
        mapper.insert(draft);
        return detail(draft.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformTemplateVO saveDraft(Long id, PlatformTemplateSaveDTO request) {
        ProjectTemplateEntity entity = requireEntity(id);
        if (!"DRAFT".equals(entity.getPublishStatus())) {
            throw BusinessException.conflict("只有草稿版本可以编辑，请先新建版本");
        }
        validateContent(request.getContentJson());
        entity.setTmplName(request.getTmplName().trim());
        entity.setContentJson(request.getContentJson());
        entity.setChangelog(request.getChangelog());
        mapper.updateById(entity);
        return detail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformTemplateVO publish(Long id) {
        ProjectTemplateEntity entity = requireEntity(id);
        if (!"DRAFT".equals(entity.getPublishStatus())) {
            throw BusinessException.conflict("只有草稿版本可以发布");
        }
        validateContent(entity.getContentJson());
        // 同一模板只保留一个已发布版本，先下线旧版再发布新版
        mapper.offlinePublished(entity.getTmplCode());
        entity.setPublishStatus("PUBLISHED");
        entity.setStatus(1);
        entity.setPublishedAt(LocalDateTime.now());
        entity.setPublishedBy(UserContext.get() == null ? null : UserContext.get().getPrincipalId());
        mapper.updateById(entity);
        return detail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformTemplateVO offline(Long id) {
        ProjectTemplateEntity entity = requireEntity(id);
        if (!"PUBLISHED".equals(entity.getPublishStatus())) {
            throw BusinessException.conflict("只有已发布版本可以下架");
        }
        entity.setPublishStatus("OFFLINE");
        mapper.updateById(entity);
        return detail(id);
    }

    private ProjectTemplateEntity requireEntity(Long id) {
        ProjectTemplateEntity entity = mapper.selectById(id);
        if (entity == null) {
            throw BusinessException.notFound("模板不存在");
        }
        return entity;
    }

    // 模板内容决定新建项目的阶段骨架，必须是合法 JSON 且 phases 为字符串数组
    private void validateContent(String contentJson) {
        try {
            JsonNode root = objectMapper.readTree(contentJson);
            if (root == null || !root.isObject()) {
                throw BusinessException.badRequest("模板内容必须是 JSON 对象");
            }
            JsonNode phases = root.get("phases");
            if (phases == null || !phases.isArray()) {
                throw BusinessException.badRequest("模板内容必须包含 phases 数组");
            }
            for (JsonNode phase : phases) {
                if (!phase.isTextual() || phase.asText().isBlank()) {
                    throw BusinessException.badRequest("phases 必须是非空字符串数组");
                }
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw BusinessException.badRequest("模板内容不是合法 JSON");
        }
    }
}
