package com.teamcollab.service.file;

import java.time.Duration;

// 对象存储服务。
// 两条铁律：
//   1) 二进制<b>不经过应用服务器</b>：上传只签预签名凭证，前端直传；下载只签 URL
//   2) 库里只存 storage_key，不存文件本体
// 当前实现是本地磁盘（开发/单机够用），接 OSS/MinIO 时替换本接口实现即可，
// 业务侧（导出中心、项目文件）不用改。
public interface ObjectStorageService {

    // 写入对象，返回 storage_key
    String put(String key, byte[] content, String contentType);

    // 读取对象内容（本地实现直接读盘；对象存储实现应改为流式转发）
    byte[] get(String key);

    // 删除对象（逻辑删除文件记录时是否真删由业务决定）
    void delete(String key);

    // 生成带签名的下载相对路径，有效期由 ttl 决定
    String signedUrl(String key, Duration ttl, String fileName);

    // 校验签名是否有效（下载入口调用）
    boolean verify(String key, long expireAt, String fileName, String sign);

    // 生成直传凭证：前端拿到 URL 后直接 PUT 二进制，后端不中转
    // 接 OSS/MinIO 时这里返回真实预签名 URL；本地实现指向 /api/storage/upload
    String signedUploadUrl(String key, Duration ttl);

    // 校验上传签名
    boolean verifyUpload(String key, long expireAt, String sign);
}
