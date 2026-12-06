package com.teamcollab.service.notification.impl;

import com.teamcollab.context.UserContext;
import com.teamcollab.dto.NotificationDispatchDTO;
import com.teamcollab.mapper.notification.NotificationMapper;
import com.teamcollab.mapper.notification.NotificationPreferenceMapper;
import com.teamcollab.mapper.notification.NotificationRecipientMapper;
import com.teamcollab.mapper.notification.NotificationTemplateMapper;
import com.teamcollab.pojo.entity.NotificationEntity;
import com.teamcollab.pojo.entity.NotificationPreferenceEntity;
import com.teamcollab.pojo.entity.NotificationTemplateEntity;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.notification.NotificationService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.NotificationVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

// 通知服务实现。
// 关键设计：
//   1) 站内信不可退订——IN_APP 不做偏好判断，否则用户退订后就收不到钱相关的通知
//   2) 邮件/短信按 notification_preference 过滤，退订的渠道不发
//   3) 去重靠 uk_event_receiver：重复消费插入失败即视为已发
@Service
public class NotificationServiceImpl implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);

    private static final String CHANNEL_IN_APP = "IN_APP";
    private static final String CHANNEL_EMAIL = "EMAIL";
    private static final String CHANNEL_SMS = "SMS";

    private final NotificationMapper notificationMapper;
    private final NotificationTemplateMapper templateMapper;
    private final NotificationPreferenceMapper preferenceMapper;
    private final NotificationRecipientMapper recipientMapper;
    private final IdGenerator idGenerator;

    public NotificationServiceImpl(NotificationMapper notificationMapper,
                                   NotificationTemplateMapper templateMapper,
                                   NotificationPreferenceMapper preferenceMapper,
                                   NotificationRecipientMapper recipientMapper,
                                   IdGenerator idGenerator) {
        this.notificationMapper = notificationMapper;
        this.templateMapper = templateMapper;
        this.preferenceMapper = preferenceMapper;
        this.recipientMapper = recipientMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void dispatch(NotificationDispatchDTO dispatch, String eventId) {
        // 模板缺失属于配置问题：抛出去让消息进退避队列并最终进死信，
        // 不要静默丢消息——那是"消费成功但其实没发"的最坏情况
        NotificationTemplateEntity template = templateMapper.selectPreferredByCode(dispatch.getTemplateCode());
        if (template == null) {
            throw new IllegalStateException("通知模板不存在或已停用：" + dispatch.getTemplateCode());
        }

        List<Long> receivers = resolveReceivers(dispatch);
        if (receivers.isEmpty()) {
            log.warn("通知没有可用的接收人 templateCode={} tenantId={}",
                    dispatch.getTemplateCode(), dispatch.getTenantId());
            return;
        }

        String title = render(template.getTitleTpl(), dispatch.getVariables());
        String content = render(template.getContentTpl(), dispatch.getVariables());

        for (Long receiverId : receivers) {
            // 站内信一律落库：它不可退订，也是外部渠道失败时的兜底。
            // 外部渠道再按偏好单独判断。
            insertInApp(dispatch, eventId, receiverId, title, content, template);
            dispatchExternal(dispatch, receiverId, title, content, template);
        }
    }

    @Override
    public PageResult<NotificationVO> myNotifications(Integer readFlag, int page, int size) {
        Long receiverId = UserContext.tenantMemberId();
        int offset = (page - 1) * size;
        List<NotificationEntity> rows = notificationMapper.selectPageByReceiver(receiverId, readFlag, offset, size);
        long total = notificationMapper.countByReceiver(receiverId, readFlag);
        List<NotificationVO> items = new ArrayList<>(rows.size());
        for (NotificationEntity row : rows) {
            NotificationVO vo = new NotificationVO();
            BeanUtils.copyProperties(row, vo);
            items.add(vo);
        }
        return PageResult.of(page, size, total, items);
    }

    @Override
    public long unreadCount(Long receiverId) {
        return notificationMapper.countUnread(receiverId);
    }

    @Override
    public void markRead(Long id) {
        Long receiverId = UserContext.tenantMemberId();
        int updated = notificationMapper.markRead(id, receiverId);
        if (updated == 0) {
            // 不是自己的通知，或已经读过：都按成功返回，避免前端反复重试
            log.debug("通知已读未变更 id={} receiverId={}", id, receiverId);
        }
    }

    @Override
    public void markAllRead() {
        notificationMapper.markAllRead(UserContext.tenantMemberId());
    }

    @Override
    public void notifyMembers(NotificationDispatchDTO dispatch) {
        // 由业务直接触发的通知没有 MQ 事件 ID，用业务单号拼一个稳定的键，
        // 这样重复调用也不会重复发
        String eventId = "direct:" + dispatch.getBizType() + ":" + dispatch.getBizNo();
        dispatch(dispatch, eventId);
    }

    // 接收人策略：TENANT_ADMIN 找组长与管理员，EXPLICIT 用调用方给的 ID
    private List<Long> resolveReceivers(NotificationDispatchDTO dispatch) {
        if ("EXPLICIT".equalsIgnoreCase(dispatch.getReceivers())) {
            return dispatch.getReceiverIds() == null ? Collections.emptyList() : dispatch.getReceiverIds();
        }
        if (dispatch.getReceiverIds() != null && !dispatch.getReceiverIds().isEmpty()) {
            return dispatch.getReceiverIds();
        }
        if (dispatch.getTenantId() == null) {
            return Collections.emptyList();
        }
        return recipientMapper.selectTenantAdminIds(dispatch.getTenantId());
    }

    private void insertInApp(NotificationDispatchDTO dispatch, String eventId, Long receiverId,
                             String title, String content, NotificationTemplateEntity template) {
        NotificationEntity entity = new NotificationEntity();
        entity.setId(idGenerator.nextId());
        entity.setTenantId(dispatch.getTenantId());
        entity.setEventId(eventId);
        entity.setReceiverId(receiverId);
        entity.setTitle(title);
        entity.setContent(content);
        entity.setChannel(CHANNEL_IN_APP);
        entity.setTemplateCode(template.getTemplateCode());
        entity.setBizType(dispatch.getBizType());
        entity.setBizId(dispatch.getBizId());
        entity.setLinkUrl(dispatch.getLinkUrl());
        entity.setReadFlag(0);
        entity.setSendStatus("SENT");
        entity.setSentAt(LocalDateTime.now());
        entity.setRetryCount(0);
        try {
            notificationMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            // 同一事件同一接收人已发过：重复消费的正常情况，不算错误
            log.debug("通知已发送过，跳过 eventId={} receiverId={}", eventId, receiverId);
        }
    }

    // 邮件/短信：当前只做偏好判断与日志留痕。
    // 接真实供应商时在这里调用网关，其余逻辑（去重、偏好、模板）都不用改。
    private void dispatchExternal(NotificationDispatchDTO dispatch, Long receiverId,
                                  String title, String content, NotificationTemplateEntity template) {
        for (String channel : List.of(CHANNEL_EMAIL, CHANNEL_SMS)) {
            if (!isChannelEnabled(receiverId, template.getScene(), channel)) {
                continue;
            }
            NotificationRecipientMapper.Contact contact = recipientMapper.selectContact(receiverId);
            if (contact == null) {
                continue;
            }
            boolean hasTarget = CHANNEL_EMAIL.equals(channel) ? contact.getEmail() != null : contact.getPhone() != null;
            if (!hasTarget) {
                continue;
            }
            // 未接入供应商：只记录"本应发送"，便于联调时确认偏好过滤生效
            log.info("外部渠道通知待发送 channel={} receiverId={} title={}", channel, receiverId, title);
        }
    }

    // 渠道是否开启。站内信不可退订，直接返回 true。
    private boolean isChannelEnabled(Long memberId, String scene, String channel) {
        if (CHANNEL_IN_APP.equals(channel)) {
            return true;
        }
        NotificationPreferenceEntity preference = preferenceMapper.selectOne(memberId, scene, channel);
        return preference == null || preference.getEnabled() == null || preference.getEnabled() == 1;
    }

    // 模板渲染：把 ${key} 换成变量值，缺变量时保留占位符便于发现配置漏项
    private String render(String template, Map<String, Object> variables) {
        if (template == null) {
            return "";
        }
        if (variables == null || variables.isEmpty()) {
            return template;
        }
        String result = template;
        for (Map.Entry<String, Object> entry : variables.entrySet()) {
            String placeholder = "${" + entry.getKey() + "}";
            String value = entry.getValue() == null ? "" : String.valueOf(entry.getValue());
            result = result.replace(placeholder, value);
        }
        return result;
    }
}
