package com.teamcollab.service.file.impl;

import com.teamcollab.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// 文件安全检查：扩展名白名单 + MIME 魔数校验。
//
// 为什么两者都要：
//   只看扩展名 → 把 exe 改成 .jpg 就能传上来
//   只看 MIME   → MIME 是客户端声明的，同样可伪造
//   只有读文件头几个字节（魔数）才能确认"它到底是什么"
//
// 白名单而不是黑名单：新出现的可执行后缀永远列不全。
@Component
public class FileSecurityValidator {

    // 扩展名白名单（小写，不含点）
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "gif", "webp", "bmp",
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "txt", "md", "csv", "json", "xml",
            "zip", "7z", "rar",
            "dwg", "dxf",
            "mp4", "mov"
    );

    // 扩展名 → 期望的魔数（可为多个候选）
    private static final Map<String, byte[][]> MAGIC_BYTES = new LinkedHashMap<>();

    static {
        // JPEG: FF D8 FF
        MAGIC_BYTES.put("jpg", new byte[][]{{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}});
        MAGIC_BYTES.put("jpeg", new byte[][]{{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}});
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        MAGIC_BYTES.put("png", new byte[][]{{(byte) 0x89, 0x50, 0x4E, 0x47}});
        // GIF: GIF8
        MAGIC_BYTES.put("gif", new byte[][]{{0x47, 0x49, 0x46, 0x38}});
        // PDF: %PDF
        MAGIC_BYTES.put("pdf", new byte[][]{{0x25, 0x50, 0x44, 0x46}});
        // zip 容器：docx/xlsx/pptx/zip/7z 都以 PK 开头
        byte[] zipMagic = {0x50, 0x4B, 0x03, 0x04};
        MAGIC_BYTES.put("zip", new byte[][]{zipMagic});
        MAGIC_BYTES.put("docx", new byte[][]{zipMagic});
        MAGIC_BYTES.put("xlsx", new byte[][]{zipMagic});
        MAGIC_BYTES.put("pptx", new byte[][]{zipMagic});
        // 老版 Office（OLE 复合文档）：D0 CF 11 E0
        byte[] oleMagic = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0};
        MAGIC_BYTES.put("doc", new byte[][]{oleMagic});
        MAGIC_BYTES.put("xls", new byte[][]{oleMagic});
        MAGIC_BYTES.put("ppt", new byte[][]{oleMagic});
        // RAR: Rar!
        MAGIC_BYTES.put("rar", new byte[][]{{0x52, 0x61, 0x72, 0x21}});
        // MP4/MOV: ftyp 在第 4-7 字节，这里只校验前 4 字节长度标记不做强校验
        // 文本类没有魔数，走"前若干字节不含 NUL"的宽松判断
    }

    // 文本类扩展名：允许没有魔数
    private static final Set<String> TEXT_EXTENSIONS = Set.of(
            "txt", "md", "csv", "json", "xml", "dwg", "dxf", "webp", "bmp", "7z", "mp4", "mov");

    // 从文件名取小写扩展名
    public String extensionOf(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    // 扩展名白名单校验：不在白名单直接拒
    public void assertExtensionAllowed(String fileName) {
        String ext = extensionOf(fileName);
        if (ext.isEmpty()) {
            throw BusinessException.badRequest("文件名缺少扩展名");
        }
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw BusinessException.badRequest("不允许上传该类型的文件：" + ext);
        }
    }

    // 魔数校验：读文件头，与扩展名期望的字节比对
    public void assertMagicMatches(String fileName, byte[] head) {
        String ext = extensionOf(fileName);
        byte[][] expected = MAGIC_BYTES.get(ext);
        if (expected == null) {
            if (TEXT_EXTENSIONS.contains(ext)) {
                // 文本类没有魔数，只做"不含 NUL 字节"的宽松判断，挡住二进制伪装
                if (head != null) {
                    for (byte b : head) {
                        if (b == 0) {
                            throw BusinessException.badRequest("文件内容与扩展名不符：" + fileName);
                        }
                    }
                }
                return;
            }
            // 没有定义魔数的类型只做白名单校验
            return;
        }
        if (head == null || head.length < 4) {
            throw BusinessException.badRequest("文件内容为空或过短，无法校验类型");
        }
        for (byte[] candidate : expected) {
            if (startsWith(head, candidate)) {
                return;
            }
        }
        throw BusinessException.badRequest("文件内容与扩展名不符，已拒绝：" + fileName);
    }

    // 是否图片（预览走图片直出）
    public boolean isImage(String ext) {
        return Set.of("jpg", "jpeg", "png", "gif", "webp", "bmp").contains(ext);
    }

    // 是否 Office 文档（预览需要转 PDF）
    public boolean isOffice(String ext) {
        return Set.of("doc", "docx", "xls", "xlsx", "ppt", "pptx").contains(ext);
    }

    private boolean startsWith(byte[] head, byte[] magic) {
        if (head.length < magic.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if (head[i] != magic[i]) {
                return false;
            }
        }
        return true;
    }
}
