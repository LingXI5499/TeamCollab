package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.DictItemRequest;
import com.teamtask.pojo.dto.DictTypeRequest;
import com.teamtask.pojo.entity.DictItem;
import com.teamtask.pojo.entity.DictType;
import com.teamtask.service.DictService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dicts")
@RequiredArgsConstructor
public class DictController {

    private final DictService dictService;

    @GetMapping("/types")
    public Result<List<DictType>> types() {
        return Result.ok(dictService.types());
    }

    @PostMapping("/types")
    public Result<DictType> createType(@RequestBody DictTypeRequest request) {
        return Result.ok(dictService.createType(request));
    }

    @PutMapping("/types/{id}")
    public Result<DictType> updateType(@PathVariable Long id, @RequestBody DictTypeRequest request) {
        return Result.ok(dictService.updateType(id, request));
    }

    @DeleteMapping("/types/{id}")
    public Result<Void> deleteType(@PathVariable Long id) {
        dictService.deleteType(id);
        return Result.ok();
    }

    @GetMapping("/items")
    public Result<List<DictItem>> items(@RequestParam(required = false) Long typeId,
                                        @RequestParam(required = false) String code) {
        return Result.ok(dictService.items(typeId, code));
    }

    @PostMapping("/items")
    public Result<DictItem> createItem(@RequestBody DictItemRequest request) {
        return Result.ok(dictService.createItem(request));
    }

    @PutMapping("/items/{id}")
    public Result<DictItem> updateItem(@PathVariable Long id, @RequestBody DictItemRequest request) {
        return Result.ok(dictService.updateItem(id, request));
    }

    @DeleteMapping("/items/{id}")
    public Result<Void> deleteItem(@PathVariable Long id) {
        dictService.deleteItem(id);
        return Result.ok();
    }
}
