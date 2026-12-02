package com.teamcollab.file;

import com.teamcollab.exception.BusinessException;
import com.teamcollab.service.file.impl.FileSecurityValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// 文件安全检查的单元测试：扩展名白名单 + 魔数校验。
// 这层是"伪装扩展名"的唯一防线，必须钉死行为：
//   把 exe 改名成 .jpg、把 zip 改名成 .png 都要被拒。
class FileSecurityTest {

    private final FileSecurityValidator validator = new FileSecurityValidator();

    @Test
    @DisplayName("扩展名白名单：可执行文件与脚本一律拒")
    void rejectDangerousExtensions() {
        for (String name : new String[]{"a.exe", "a.bat", "a.sh", "a.jar", "a.php"}) {
            assertThrows(BusinessException.class, () -> validator.assertExtensionAllowed(name), name);
        }
        assertDoesNotThrow(() -> validator.assertExtensionAllowed("验收报告.pdf"));
        assertDoesNotThrow(() -> validator.assertExtensionAllowed("需求.DOCX"));
    }

    @Test
    @DisplayName("扩展名取小写，无扩展名直接拒")
    void extensionParsing() {
        assertEquals("pdf", validator.extensionOf("A.PDF"));
        assertEquals("", validator.extensionOf("README"));
        assertThrows(BusinessException.class, () -> validator.assertExtensionAllowed("README"));
    }

    @Test
    @DisplayName("魔数校验：PNG/JPG/PDF 的正常文件头通过")
    void acceptRealMagic() {
        assertDoesNotThrow(() -> validator.assertMagicMatches("a.png",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}));
        assertDoesNotThrow(() -> validator.assertMagicMatches("a.jpg",
                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}));
        assertDoesNotThrow(() -> validator.assertMagicMatches("a.pdf",
                "%PDF-1.7".getBytes()));
        assertDoesNotThrow(() -> validator.assertMagicMatches("a.docx",
                new byte[]{0x50, 0x4B, 0x03, 0x04, 0x14, 0x00}));
    }

    @Test
    @DisplayName("魔数校验：把 zip 改名成 png 被拒")
    void rejectFakeExtension() {
        byte[] zipHead = {0x50, 0x4B, 0x03, 0x04, 0x14, 0x00};
        BusinessException e = assertThrows(BusinessException.class,
                () -> validator.assertMagicMatches("fake.png", zipHead));
        assertTrue(e.getMessage().contains("不符"), e.getMessage());
    }

    @Test
    @DisplayName("文本类没有魔数，但含 NUL 字节的二进制伪装会被拒")
    void rejectBinaryDisguisedAsText() {
        assertDoesNotThrow(() -> validator.assertMagicMatches("note.md", "正常文本".getBytes()));
        assertThrows(BusinessException.class,
                () -> validator.assertMagicMatches("note.md", new byte[]{0x41, 0x00, 0x42, 0x43}));
    }

    @Test
    @DisplayName("图片与 Office 分类判断")
    void classify() {
        assertTrue(validator.isImage("png"));
        assertTrue(validator.isOffice("xlsx"));
        assertTrue(!validator.isImage("pdf"));
    }
}
