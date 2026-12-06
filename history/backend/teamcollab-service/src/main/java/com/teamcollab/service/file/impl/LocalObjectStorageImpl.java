package com.teamcollab.service.file.impl;

import com.teamcollab.service.file.ObjectStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;

// 本地磁盘实现的对象存储。
// 路径规则与 AGENTS.md 的对象存储约定一致：tenant/{tid}/project/{pid}/file/{hash前2}/uuid.ext
// 有效期与签名：URL 带 exp 与 sign 两个参数，签名 = HMAC-SHA256(key|exp|fileName, secret)，
// 下载入口校验签名与过期时间，避免"知道 key 就能下别人文件"。
@Service
public class LocalObjectStorageImpl implements ObjectStorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalObjectStorageImpl.class);

    private final Path baseDir;
    private final String secret;

    public LocalObjectStorageImpl(@Value("${teamcollab.storage.local-dir:./storage}") String baseDir,
                                  @Value("${teamcollab.storage.secret:teamcollab-dev-storage-secret}") String secret) {
        this.baseDir = Paths.get(baseDir).toAbsolutePath().normalize();
        this.secret = secret;
        try {
            Files.createDirectories(this.baseDir);
        } catch (IOException e) {
            log.warn("对象存储目录创建失败，导出与文件功能将不可用：{}", e.getMessage());
        }
    }

    @Override
    public String put(String key, byte[] content, String contentType) {
        Path target = resolveSafe(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
            return key;
        } catch (IOException e) {
            // 存储失败必须抛出去：导出任务要置 FAILED 并通知用户，不能假装成功
            throw new IllegalStateException("写入对象存储失败：" + key, e);
        }
    }

    @Override
    public byte[] get(String key) {
        Path target = resolveSafe(key);
        try {
            return Files.readAllBytes(target);
        } catch (IOException e) {
            throw new IllegalStateException("读取对象失败：" + key, e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolveSafe(key));
        } catch (IOException e) {
            log.warn("删除对象失败 key={} err={}", key, e.getMessage());
        }
    }

    @Override
    public String signedUrl(String key, Duration ttl, String fileName) {
        long expireAt = System.currentTimeMillis() + ttl.toMillis();
        String sign = sign("GET", key, expireAt, fileName);
        return "/api/storage/objects?key=" + encode(key)
                + "&exp=" + expireAt
                + "&name=" + encode(fileName == null ? "" : fileName)
                + "&sign=" + sign;
    }

    @Override
    public boolean verify(String key, long expireAt, String fileName, String sign) {
        if (System.currentTimeMillis() > expireAt) {
            // 过期即失效：签名链接是临时凭证，不做"过期后还能用"的兼容
            return false;
        }
        String expected = sign("GET", key, expireAt, fileName);
        return constantTimeEquals(expected, sign);
    }

    private boolean constantTimeEquals(String expected, String actual) {
        if (actual == null || expected.length() != actual.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < expected.length(); i++) {
            diff |= expected.charAt(i) ^ actual.charAt(i);
        }
        return diff == 0;
    }

    @Override
    public String signedUploadUrl(String key, Duration ttl) {
        long expireAt = System.currentTimeMillis() + ttl.toMillis();
        // 上传签名与下载签名分开算（加 PUT 前缀），避免下载链接被拿来当上传用
        String sign = sign("PUT", key, expireAt, "");
        return "/api/storage/upload?key=" + encode(key) + "&exp=" + expireAt + "&sign=" + sign;
    }

    @Override
    public boolean verifyUpload(String key, long expireAt, String sign) {
        if (System.currentTimeMillis() > expireAt) {
            return false;
        }
        return constantTimeEquals(sign("PUT", key, expireAt, ""), sign);
    }

    // 归一化并防止路径穿越：key 里出现 .. 一律拒绝
    private Path resolveSafe(String key) {
        if (key == null || key.isBlank() || key.contains("..")) {
            throw new IllegalArgumentException("非法的对象 key");
        }
        Path target = baseDir.resolve(key).normalize();
        if (!target.startsWith(baseDir)) {
            throw new IllegalArgumentException("非法的对象 key");
        }
        return target;
    }

    private String sign(String method, String key, long expireAt, String fileName) {
        String plain = method + "|" + key + "|" + expireAt + "|" + (fileName == null ? "" : fileName);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] bytes = mac.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("下载签名计算失败", e);
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
