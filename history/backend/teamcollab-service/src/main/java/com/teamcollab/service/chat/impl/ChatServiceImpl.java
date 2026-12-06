package com.teamcollab.service.chat.impl;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.ChannelCreateDTO;
import com.teamcollab.dto.MessageSendDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.chat.ChatChannelMapper;
import com.teamcollab.mapper.chat.ChatMessageMapper;
import com.teamcollab.mapper.chat.ChatReadCursorMapper;
import com.teamcollab.pojo.entity.ChatChannelEntity;
import com.teamcollab.pojo.entity.ChatMessageEntity;
import com.teamcollab.pojo.entity.ChatReadCursorEntity;
import com.teamcollab.service.audit.AuditLogService;
import com.teamcollab.service.chat.ChatService;
import com.teamcollab.service.outbox.OutboxService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.ChatChannelVO;
import com.teamcollab.vo.ChatMessageSliceVO;
import com.teamcollab.vo.ChatMessageVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 群聊服务实现。
// 四个关键点：
//   1) 发送先限流再落库：单用户 10 秒 20 条，超限 429（防刷屏）
//   2) clientMsgId 幂等：弱网重发不会产生重复消息，重复提交返回已存在的那条
//   3) 消息落库后写 outbox，由 ChatPushListener 广播，不在业务里直接推 WS
//   4) 未读实时 COUNT，不做冗余计数（并发写放大且容易算错）
@Service
public class ChatServiceImpl implements ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatServiceImpl.class);

    // 限流：10 秒 20 条
    private static final int RATE_LIMIT = 20;
    private static final Duration RATE_WINDOW = Duration.ofSeconds(10);
    private static final String RATE_KEY_PREFIX = "tc:chat:rate:";

    private static final String DEFAULT_CHANNEL_CODE = "group";
    private static final String DEFAULT_CHANNEL_NAME = "项目群";

    private final ChatChannelMapper channelMapper;
    private final ChatMessageMapper messageMapper;
    private final ChatReadCursorMapper cursorMapper;
    private final StringRedisTemplate redisTemplate;
    private final OutboxService outboxService;
    private final AuditLogService auditLogService;
    private final IdGenerator idGenerator;

    public ChatServiceImpl(ChatChannelMapper channelMapper,
                           ChatMessageMapper messageMapper,
                           ChatReadCursorMapper cursorMapper,
                           StringRedisTemplate redisTemplate,
                           OutboxService outboxService,
                           AuditLogService auditLogService,
                           IdGenerator idGenerator) {
        this.channelMapper = channelMapper;
        this.messageMapper = messageMapper;
        this.cursorMapper = cursorMapper;
        this.redisTemplate = redisTemplate;
        this.outboxService = outboxService;
        this.auditLogService = auditLogService;
        this.idGenerator = idGenerator;
    }

    @Override
    public List<ChatChannelVO> channels(Long projectId) {
        List<ChatChannelEntity> rows = channelMapper.selectByProject(projectId);
        Long memberId = currentMemberId();
        List<ChatChannelVO> items = new ArrayList<>(rows.size());
        for (ChatChannelEntity row : rows) {
            ChatChannelVO vo = new ChatChannelVO();
            BeanUtils.copyProperties(row, vo);
            vo.setUnread(countUnread(row.getId(), memberId));
            items.add(vo);
        }
        return items;
    }

    @Override
    public ChatChannelVO channel(Long channelId) {
        // selectById 带租户隔离：别的租户的频道这里查不到，返回 null 由调用方拒绝
        ChatChannelEntity entity = channelMapper.selectById(channelId);
        if (entity == null) {
            return null;
        }
        ChatChannelVO vo = new ChatChannelVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setUnread(0);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChatChannelVO createChannel(Long projectId, ChannelCreateDTO dto) {
        if (channelMapper.selectByProjectAndCode(projectId, dto.getChannelCode()) != null) {
            throw BusinessException.conflict("该频道编码已存在");
        }
        ChatChannelEntity channel = new ChatChannelEntity();
        channel.setId(idGenerator.nextId());
        channel.setTenantId(UserContext.tenantId());
        channel.setProjectId(projectId);
        channel.setChannelCode(dto.getChannelCode());
        channel.setChannelName(dto.getChannelName());
        channel.setChannelType("TOPIC");
        channel.setStatus("ACTIVE");
        channel.setCreatedBy(currentMemberId());
        channelMapper.insert(channel);

        ChatChannelVO vo = new ChatChannelVO();
        BeanUtils.copyProperties(channel, vo);
        vo.setUnread(0);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ensureDefaultChannel(Long projectId) {
        if (channelMapper.selectByProjectAndCode(projectId, DEFAULT_CHANNEL_CODE) != null) {
            return;
        }
        ChatChannelEntity channel = new ChatChannelEntity();
        channel.setId(idGenerator.nextId());
        channel.setTenantId(UserContext.tenantId());
        channel.setProjectId(projectId);
        channel.setChannelCode(DEFAULT_CHANNEL_CODE);
        channel.setChannelName(DEFAULT_CHANNEL_NAME);
        channel.setChannelType("PROJECT");
        channel.setStatus("ACTIVE");
        channel.setCreatedBy(currentMemberId());
        try {
            channelMapper.insert(channel);
        } catch (DuplicateKeyException e) {
            // 并发建项目群：唯一键兜底，忽略即可
            log.debug("默认频道已存在 projectId={}", projectId);
        }
    }

    @Override
    public ChatMessageSliceVO messages(Long channelId, Long beforeId, Long afterId, int size) {
        int safeSize = size <= 0 ? 20 : Math.min(size, 100);
        List<ChatMessageEntity> rows;
        if (afterId != null) {
            // 断线补齐：正序返回，客户端直接追加
            rows = messageMapper.selectAfter(channelId, afterId, safeSize);
        } else {
            // 首屏/翻历史：倒序返回，这里反转成正序，前端不用关心方向
            rows = messageMapper.selectBefore(channelId, beforeId, safeSize);
            java.util.Collections.reverse(rows);
        }

        List<ChatMessageVO> items = new ArrayList<>(rows.size());
        for (ChatMessageEntity row : rows) {
            ChatMessageVO vo = new ChatMessageVO();
            BeanUtils.copyProperties(row, vo);
            if (row.getIsDeleted() != null && row.getIsDeleted() == 1) {
                // 撤回的内容不下发：只留占位提示，避免原文明明被撤了还能被读到
                vo.setContent(null);
            }
            items.add(vo);
        }

        ChatMessageSliceVO slice = new ChatMessageSliceVO();
        slice.setItems(items);
        slice.setHasMore(rows.size() >= safeSize);
        if (!items.isEmpty()) {
            slice.setMinId(items.get(0).getId());
            slice.setMaxId(items.get(items.size() - 1).getId());
        }
        return slice;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChatMessageVO send(Long channelId, MessageSendDTO dto) {
        Long memberId = currentMemberId();
        ChatChannelEntity channel = requireChannel(channelId);
        if ("ARCHIVED".equals(channel.getStatus())) {
            throw BusinessException.conflict("频道已归档，不能发送消息");
        }

        // 1) 限流：超限直接 429，不落库
        checkRateLimit(memberId);

        // 2) 幂等：同一个 clientMsgId 重复提交，返回已存在的那条
        ChatMessageEntity existing = messageMapper.selectByClientMsgId(channelId, dto.getClientMsgId());
        if (existing != null) {
            return toVO(existing);
        }

        ChatMessageEntity message = new ChatMessageEntity();
        message.setId(idGenerator.nextId());
        message.setTenantId(channel.getTenantId());
        message.setProjectId(channel.getProjectId());
        message.setChannelId(channelId);
        message.setSenderId(memberId);
        message.setMsgType(dto.getMsgType() == null ? "TEXT" : dto.getMsgType());
        message.setContent(dto.getContent());
        message.setAttachmentId(dto.getAttachmentId());
        message.setReplyToId(dto.getReplyToId());
        message.setMentionJson(toJsonArray(dto.getMentionIds()));
        message.setClientMsgId(dto.getClientMsgId());
        try {
            messageMapper.insert(message);
        } catch (DuplicateKeyException e) {
            // 并发重发：另一条请求已经插进去了，返回它
            ChatMessageEntity duplicated = messageMapper.selectByClientMsgId(channelId, dto.getClientMsgId());
            if (duplicated != null) {
                return toVO(duplicated);
            }
            throw BusinessException.conflict("消息重复提交");
        }

        // 3) 落库成功后写 outbox，由 ChatPushListener 广播给各实例
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tenantId", channel.getTenantId());
        payload.put("channelId", channelId);
        payload.put("messageId", message.getId());
        payload.put("senderId", memberId);
        payload.put("msgType", message.getMsgType());
        payload.put("action", "MESSAGE");
        outboxService.append("CHAT", String.valueOf(channelId), "CHAT_MESSAGE_CREATED",
                "chat.message.created", payload);

        return toVO(message);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recall(Long channelId, Long messageId) {
        Long memberId = currentMemberId();
        ChatMessageEntity message = messageMapper.selectById(messageId);
        if (message == null || !channelId.equals(message.getChannelId())) {
            throw BusinessException.notFound("消息不存在");
        }
        int rows = messageMapper.recall(messageId, memberId);
        if (rows == 0) {
            // 不是本人发的：项目负责人撤回需要项目角色数据，待线 2 补齐
            throw BusinessException.forbidden("只能撤回自己发送的消息");
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tenantId", message.getTenantId());
        payload.put("channelId", channelId);
        payload.put("messageId", messageId);
        payload.put("senderId", message.getSenderId());
        payload.put("action", "RECALL");
        outboxService.append("CHAT", String.valueOf(channelId), "CHAT_MESSAGE_RECALL",
                "chat.message.created", payload);

        auditLogService.success("CHAT_RECALL", "CHAT_MESSAGE", messageId, "撤回群聊消息");
    }

    @Override
    public void updateReadCursor(Long channelId, Long lastReadMessageId) {
        requireChannel(channelId);
        ChatReadCursorEntity cursor = new ChatReadCursorEntity();
        cursor.setId(idGenerator.nextId());
        cursor.setTenantId(UserContext.tenantId());
        cursor.setChannelId(channelId);
        cursor.setMemberId(currentMemberId());
        cursor.setLastReadMessageId(lastReadMessageId);
        cursorMapper.upsert(cursor);
    }

    // 未读数：没有游标时按 0 算，即整个频道都算未读
    private int countUnread(Long channelId, Long memberId) {
        ChatReadCursorEntity cursor = cursorMapper.selectByChannelMember(channelId, memberId);
        long afterId = cursor == null || cursor.getLastReadMessageId() == null
                ? 0L : cursor.getLastReadMessageId();
        return messageMapper.countUnread(channelId, afterId, memberId);
    }

    // 限流：Redis 计数 + 10 秒窗口，Redis 不可用时放行（可用性优先于限流）
    private void checkRateLimit(Long memberId) {
        String key = RATE_KEY_PREFIX + memberId;
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, RATE_WINDOW);
            }
            if (count != null && count > RATE_LIMIT) {
                throw BusinessException.tooManyRequests("发送过于频繁，请稍后再试");
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("群聊限流不可用，放行本次发送：{}", e.getMessage());
        }
    }

    private ChatChannelEntity requireChannel(Long channelId) {
        ChatChannelEntity channel = channelMapper.selectById(channelId);
        if (channel == null) {
            throw BusinessException.notFound("频道不存在");
        }
        return channel;
    }

    private Long currentMemberId() {
        LoginUser user = UserContext.require();
        if (user.getTenantMemberId() == null) {
            throw BusinessException.forbidden("请使用团队成员身份访问群聊");
        }
        return user.getTenantMemberId();
    }

    // @ 成员存成 JSON 数组字符串，查出来由前端解析
    private String toJsonArray(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(ids.get(i));
        }
        return sb.append(']').toString();
    }

    private ChatMessageVO toVO(ChatMessageEntity entity) {
        ChatMessageVO vo = new ChatMessageVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
