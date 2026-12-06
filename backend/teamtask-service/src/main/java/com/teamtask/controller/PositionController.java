package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.PositionRequest;
import com.teamtask.pojo.entity.Position;
import com.teamtask.service.PositionService;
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
@RequestMapping("/api/positions")
@RequiredArgsConstructor
public class PositionController {

    private final PositionService positionService;

    @GetMapping
    public Result<List<Position>> list() {
        return Result.ok(positionService.list());
    }

    @PostMapping
    public Result<Position> create(@Valid @RequestBody PositionRequest request) {
        return Result.ok(positionService.create(request));
    }

    @PutMapping("/{id}")
    public Result<Position> update(@PathVariable Long id, @Valid @RequestBody PositionRequest request) {
        return Result.ok(positionService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        positionService.delete(id);
        return Result.ok();
    }
}
