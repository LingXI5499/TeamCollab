package com.teamcollab.controller.file;

import com.teamcollab.service.file.ObjectStorageService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

// 签名下载入口。
// 这个接口<b>不校验登录态</b>：凭证就是 URL 上的签名与过期时间，
// 与 OSS 预签名 URL 的语义一致（谁拿到链接谁能在有效期内下载，所以有效期只有 5 分钟）。
// 路径已在 SecurityConfig 与 JwtAuthenticationFilter 白名单里。
@RestController
@RequestMapping("/api/storage")
public class StorageController {

    private final ObjectStorageService storageService;

    public StorageController(ObjectStorageService storageService) {
        this.storageService = storageService;
    }

    @GetMapping("/objects")
    public void download(@RequestParam String key,
                         @RequestParam long exp,
                         @RequestParam(required = false, defaultValue = "") String name,
                         @RequestParam String sign,
                         HttpServletResponse response) throws IOException {
        if (!storageService.verify(key, exp, name, sign)) {
            // 签名不对或已过期：403，不暴露"是 key 不存在还是签名错"
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        byte[] content = storageService.get(key);
        String fileName = name.isBlank() ? "download" : name;
        response.setContentType("application/octet-stream");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''"
                + URLEncoder.encode(fileName, StandardCharsets.UTF_8));
        response.setContentLength(content.length);
        response.getOutputStream().write(content);
        response.flushBuffer();
    }

    // 直传入口（本地实现）。
    // 生产接 OSS/MinIO 时前端直传对象存储，这个接口不会被调用；
    // 保留它是为了让"直传 → 落元数据"整条链路在本地能真实跑通。
    @PutMapping("/upload")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void upload(@RequestParam String key,
                       @RequestParam long exp,
                       @RequestParam String sign,
                       @RequestBody byte[] content,
                       HttpServletResponse response) {
        if (!storageService.verifyUpload(key, exp, sign)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        // 单对象上限 200MB，与 spring.servlet.multipart 配置保持一致的量级
        if (content == null || content.length == 0) {
            throw new com.teamcollab.exception.BusinessException(
                    com.teamcollab.enums.ResultCode.BAD_REQUEST, "上传内容为空");
        }
        storageService.put(key, content, "application/octet-stream");
    }
}
