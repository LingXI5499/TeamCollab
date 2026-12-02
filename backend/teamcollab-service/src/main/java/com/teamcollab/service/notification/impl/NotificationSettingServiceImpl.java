package com.teamcollab.service.notification.impl;

import com.teamcollab.context.UserContext;
import com.teamcollab.dto.NotificationPreferenceUpdateDTO;
import com.teamcollab.dto.NotificationTemplateSaveDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.notification.NotificationPreferenceMapper;
import com.teamcollab.mapper.notification.NotificationTemplateMapper;
import com.teamcollab.pojo.entity.NotificationPreferenceEntity;
import com.teamcollab.pojo.entity.NotificationTemplateEntity;
import com.teamcollab.service.notification.NotificationSettingService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.NotificationPreferenceVO;
import com.teamcollab.vo.NotificationTemplateVO;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 通知模板与偏好实现。
// 两个细节：
//   1) 偏好读取要"补默认值"：库里没有记录 = 默认接收，前端不该自己猜
//   2) 站内信强制开启：写库时把 enabled 掰回 1，避免出现"退订了却还在发"的矛盾状态
@Service
public class NotificationSettingServiceImpl implements NotificationSettingService {

    private static final String CHANNEL_IN_APP = "IN_APP";

    // 默认场景，与模板 scene 对齐；新增场景时这里同步加，前端才有完整的开关列表
    private static final List<String> DEFAULT_SCENES = List.of("BILLING", "TASK", "PROJECT", "TEAM");

    // 可退订的外部渠道（站内信不在其中）
    private static final List<String> EXTERNAL_CHANNELS = List.of("EMAIL", "SMS");

    private final NotificationTemplateMapper templateMapper;
    private final NotificationPreferenceMapper preferenceMapper;
    private final IdGenerator idGenerator;

    public NotificationSettingServiceImpl(NotificationTemplateMapper templateMapper,
                                          NotificationPreferenceMapper preferenceMapper,
                                          IdGenerator idGenerator) {
        this.templateMapper = templateMapper;
        this.preferenceMapper = preferenceMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public List<NotificationTemplateVO> listTemplates(String scene, Integer status) {
        List<NotificationTemplateEntity> rows = templateMapper.selectList(scene, status);
        List<NotificationTemplateVO> items = new ArrayList<>(rows.size());
        for (NotificationTemplateEntity row : rows) {
            NotificationTemplateVO vo = new NotificationTemplateVO();
            BeanUtils.copyProperties(row, vo);
            items.add(vo);
        }
        return items;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public NotificationTemplateVO createTemplate(NotificationTemplateSaveDTO dto) {
        NotificationTemplateEntity existing =
                templateMapper.selectByCodeAndChannel(dto.getTemplateCode(), dto.getChannel());
        if (existing != null) {
            throw BusinessException.conflict("该模板编码在 " + dto.getChannel() + " 渠道下已存在");
        }
        NotificationTemplateEntity entity = new NotificationTemplateEntity();
        entity.setId(idGenerator.nextId());
        entity.setTemplateCode(dto.getTemplateCode());
        entity.setTemplateName(dto.getTemplateName());
        entity.setScene(dto.getScene());
        entity.setChannel(dto.getChannel());
        entity.setTitleTpl(dto.getTitleTpl());
        entity.setContentTpl(dto.getContentTpl());
        entity.setVariablesJson(dto.getVariablesJson());
        entity.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        try {
            templateMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            // 并发创建同编码模板：唯一键兜底
            throw BusinessException.conflict("该模板编码在 " + dto.getChannel() + " 渠道下已存在");
        }
        return toVO(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public NotificationTemplateVO updateTemplate(Long id, NotificationTemplateSaveDTO dto) {
        NotificationTemplateEntity entity = templateMapper.selectById(id);
        if (entity == null) {
            throw BusinessException.notFound("通知模板不存在");
        }
        // 编码与渠道不允许改：它们是模板的对外契约，改了等于换了一个模板
        entity.setTemplateName(dto.getTemplateName());
        entity.setScene(dto.getScene());
        entity.setTitleTpl(dto.getTitleTpl());
        entity.setContentTpl(dto.getContentTpl());
        entity.setVariablesJson(dto.getVariablesJson());
        if (dto.getStatus() != null) {
            entity.setStatus(dto.getStatus());
        }
        templateMapper.update(entity);
        return toVO(entity);
    }

    @Override
    public List<NotificationPreferenceVO> myPreferences() {
        Long memberId = UserContext.tenantMemberId();
        List<NotificationPreferenceEntity> existing = preferenceMapper.selectByMember(memberId);

        // 已配置的优先，未配置的补默认（开启）
        Map<String, Integer> configured = new LinkedHashMap<>();
        for (NotificationPreferenceEntity entity : existing) {
            configured.put(entity.getScene() + "|" + entity.getChannel(), entity.getEnabled());
        }

        List<NotificationPreferenceVO> result = new ArrayList<>();
        for (String scene : DEFAULT_SCENES) {
            // 站内信：恒开启、不可退订
            result.add(build(scene, CHANNEL_IN_APP, 1));
            for (String channel : EXTERNAL_CHANNELS) {
                Integer enabled = configured.getOrDefault(scene + "|" + channel, 1);
                result.add(build(scene, channel, enabled));
            }
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateMyPreferences(NotificationPreferenceUpdateDTO dto) {
        Long memberId = UserContext.tenantMemberId();
        Long tenantId = UserContext.tenantId();
        for (NotificationPreferenceUpdateDTO.Item item : dto.getItems()) {
            // 站内信不可退订：即使前端传了 0，服务端也掰回 1
            int enabled = CHANNEL_IN_APP.equals(item.getChannel()) ? 1 : (item.getEnabled() == 0 ? 0 : 1);
            NotificationPreferenceEntity entity = new NotificationPreferenceEntity();
            entity.setId(idGenerator.nextId());
            entity.setTenantId(tenantId);
            entity.setMemberId(memberId);
            entity.setScene(item.getScene());
            entity.setChannel(item.getChannel());
            entity.setEnabled(enabled);
            // upsert：有则改、无则插，(member_id, scene, channel) 唯一
            preferenceMapper.upsert(entity);
        }
    }

    private NotificationPreferenceVO build(String scene, String channel, Integer enabled) {
        NotificationPreferenceVO vo = new NotificationPreferenceVO();
        vo.setScene(scene);
        vo.setChannel(channel);
        vo.setEnabled(enabled);
        vo.setUnsubscribable(!CHANNEL_IN_APP.equals(channel));
        return vo;
    }

    private NotificationTemplateVO toVO(NotificationTemplateEntity entity) {
        NotificationTemplateVO vo = new NotificationTemplateVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
