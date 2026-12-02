package com.teamcollab.controller.chat;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.MessageSendDTO;
import com.teamcollab.service.chat.ChatService;
import com.teamcollab.vo.ChatMessageSliceVO;
import com.teamcollab.vo.ChatMessageVO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// 频道消息接口：拉消息、发消息、撤回、上报已读。
// 发送只走 REST：要落库、幂等、鉴权、写审计，WS 只负责下行推送。
@RestController
@RequestMapping("/api/channels/{channelId}")
public class ChannelMessageController {

    private final ChatService chatService;

    public ChannelMessageController(ChatService chatService) {
        this.chatService = chatService;
    }

    // beforeId 往前翻历史；afterId 断线补齐。两者都不传即拉最新一页
    @GetMapping("/messages")
    @RequirePerm("project:chat:view")
    public ChatMessageSliceVO messages(@PathVariable Long channelId,
                                       @RequestParam(required = false) Long beforeId,
                                       @RequestParam(required = false) Long afterId,
                                       @RequestParam(defaultValue = "20") int size) {
        return chatService.messages(channelId, beforeId, afterId, size);
    }

    @PostMapping("/messages")
    @RequirePerm("project:chat:send")
    public ChatMessageVO send(@PathVariable Long channelId, @Valid @RequestBody MessageSendDTO dto) {
        return chatService.send(channelId, dto);
    }

    // 撤回：只置 is_deleted，不物理删除
    @DeleteMapping("/messages/{messageId}")
    @RequirePerm("project:chat:send")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void recall(@PathVariable Long channelId, @PathVariable Long messageId) {
        chatService.recall(channelId, messageId);
    }

    // 上报已读游标：只往前推，不回退
    @PutMapping("/read-cursor")
    @RequirePerm("project:chat:view")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateReadCursor(@PathVariable Long channelId, @RequestBody Map<String, Long> body) {
        chatService.updateReadCursor(channelId, body.get("lastReadMessageId"));
    }
}
