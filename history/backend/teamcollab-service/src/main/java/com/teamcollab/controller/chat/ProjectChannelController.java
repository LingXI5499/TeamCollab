package com.teamcollab.controller.chat;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.ChannelCreateDTO;
import com.teamcollab.service.chat.ChatService;
import com.teamcollab.vo.ChatChannelVO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 项目频道接口。
// 群成员 = 项目成员，不单独建群成员表；成员移出项目后不能再订阅（WS 侧校验）。
@RestController
@RequestMapping("/api/projects/{projectId}/channels")
public class ProjectChannelController {

    private final ChatService chatService;

    public ProjectChannelController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping
    @RequirePerm("project:chat:view")
    public List<ChatChannelVO> list(@PathVariable Long projectId) {
        // 项目还没有群时自动建默认群，前端第一次进入就能发消息
        chatService.ensureDefaultChannel(projectId);
        return chatService.channels(projectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("project:chat:manage")
    public ChatChannelVO create(@PathVariable Long projectId, @Valid @RequestBody ChannelCreateDTO dto) {
        return chatService.createChannel(projectId, dto);
    }
}
