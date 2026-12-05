package com.smartquote.module.system.controller;

import com.smartquote.common.result.Result;
import com.smartquote.module.system.service.DictService;
import com.smartquote.module.system.vo.DictItemVO;
import com.smartquote.security.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 字典查询接口。
 */
@RestController
@RequestMapping("/api/v1/dicts")
@RequiredArgsConstructor
@RequirePermission("system:dict")
public class DictController {

    private final DictService dictService;

    @GetMapping
    public Result<Map<String, List<DictItemVO>>> map(@RequestParam(required = false) String types) {
        return Result.ok(dictService.map(types));
    }
}
