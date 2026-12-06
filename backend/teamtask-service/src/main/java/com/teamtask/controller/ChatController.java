package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.MessageRequest;
import com.teamtask.pojo.entity.ChatChannel;
import com.teamtask.pojo.entity.ChatMessage;
import com.teamtask.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @GetMapping("/channels")
    public Result<List<ChatChannel>> channels() {
        return Result.ok(chatService.channels());
    }

    @GetMapping("/channels/{id}/messages")
    public Result<List<ChatMessage>> messages(@PathVariable Long id,
                                              @RequestParam(defaultValue = "50") int size) {
        return Result.ok(chatService.messages(id, size));
    }

    @PostMapping("/channels/{id}/messages")
    public Result<ChatMessage> send(@PathVariable Long id, @Valid @RequestBody MessageRequest request) {
        return Result.ok(chatService.send(id, request));
    }

    @PostMapping("/channels/{id}/read")
    public Result<Void> read(@PathVariable Long id) {
        chatService.markRead(id);
        return Result.ok();
    }
}
