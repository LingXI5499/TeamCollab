package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.InviteCreateRequest;
import com.teamtask.pojo.dto.MemberCreateRequest;
import com.teamtask.pojo.dto.MemberUpdateRequest;
import com.teamtask.pojo.entity.TenantInvite;
import com.teamtask.pojo.entity.TenantUser;
import com.teamtask.service.MemberService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @GetMapping
    public Result<List<TenantUser>> list() {
        return Result.ok(memberService.list());
    }

    @PostMapping
    public Result<TenantUser> create(@Valid @RequestBody MemberCreateRequest request) {
        return Result.ok(memberService.create(request));
    }

    @PutMapping("/{id}")
    public Result<TenantUser> update(@PathVariable Long id, @RequestBody MemberUpdateRequest request) {
        return Result.ok(memberService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> disable(@PathVariable Long id) {
        memberService.disable(id);
        return Result.ok();
    }

    @PostMapping("/invite")
    public Result<TenantInvite> invite(@RequestBody InviteCreateRequest request) {
        return Result.ok(memberService.invite(request));
    }

    @GetMapping("/invites")
    public Result<List<TenantInvite>> invites() {
        return Result.ok(memberService.invites());
    }
}
