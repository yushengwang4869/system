package com.smartquote.module.file.controller;

import com.smartquote.common.log.OperLog;
import com.smartquote.common.result.Result;
import com.smartquote.module.file.service.FileService;
import com.smartquote.module.file.vo.FileVO;
import com.smartquote.security.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传接口。
 */
@RestController
@RequestMapping("/api/v1/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    @PostMapping("/upload")
    @RequirePermission("product:update")
    @OperLog(module = "文件管理", action = "上传文件")
    public Result<FileVO> upload(@RequestParam("file") MultipartFile file,
                                 @RequestParam(required = false) String bizType) {
        return Result.ok(fileService.upload(file, bizType));
    }
}
