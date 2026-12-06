package com.teamcollab.doc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.service.doc.impl.DocIndexServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// 文档派生内容（content_json → Markdown / HTML）的单元测试。
// 这层不碰数据库，构造时把 mapper 传 null 即可——只测纯计算。
// 为什么要测：派生内容是检索与导出的输入，算错了会"搜不到"或"导出成乱码"，
// 而这类问题在页面上很难一眼看出来。
class DocIndexTest {

    private final DocIndexServiceImpl service =
            new DocIndexServiceImpl(null, new ObjectMapper());

    @Test
    @DisplayName("标题与段落：Markdown 与 HTML 都按层级输出")
    void headingAndParagraph() {
        String json = "{\"type\":\"doc\",\"content\":["
                + "{\"type\":\"heading\",\"attrs\":{\"level\":2},\"content\":[{\"type\":\"text\",\"text\":\"验收标准\"}]},"
                + "{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"验收人不能是负责人\"}]}"
                + "]}";
        String md = service.toMarkdown(json);
        String html = service.toHtml(json);

        assertTrue(md.contains("## 验收标准"), md);
        assertTrue(md.contains("验收人不能是负责人"), md);
        assertTrue(html.contains("<h2>验收标准</h2>"), html);
        assertTrue(html.contains("<p>验收人不能是负责人</p>"), html);
    }

    @Test
    @DisplayName("列表与代码块：结构被保留，不是一坨纯文本")
    void listAndCodeBlock() {
        String json = "{\"type\":\"doc\",\"content\":["
                + "{\"type\":\"bulletList\",\"content\":["
                + "{\"type\":\"listItem\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"先提测\"}]}]},"
                + "{\"type\":\"listItem\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"再验收\"}]}]}]},"
                + "{\"type\":\"codeBlock\",\"content\":[{\"type\":\"text\",\"text\":\"mvn test\"}]}"
                + "]}";
        String md = service.toMarkdown(json);
        String html = service.toHtml(json);

        assertTrue(md.contains("- 先提测"), md);
        assertTrue(md.contains("- 再验收"), md);
        assertTrue(md.contains("```"), md);
        assertTrue(html.contains("<ul>"), html);
        assertTrue(html.contains("<pre><code>mvn test</code></pre>"), html);
    }

    @Test
    @DisplayName("HTML 转义：用户输入的尖括号不会变成标签")
    void htmlEscaped() {
        String json = "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\","
                + "\"content\":[{\"type\":\"text\",\"text\":\"<script>alert(1)</script>\"}]}]}";
        String html = service.toHtml(json);

        assertFalse(html.contains("<script>"), "脚本标签必须被转义：" + html);
        assertTrue(html.contains("&lt;script&gt;"), html);
    }

    @Test
    @DisplayName("坏 JSON 不抛异常：派生失败不能阻断保存")
    void malformedJsonDegrades() {
        assertEquals("", service.toMarkdown("not-a-json"));
        assertEquals("", service.toHtml("{broken"));
    }

    @Test
    @DisplayName("加粗与行内代码：Markdown 标记与 HTML 标签都能出来")
    void inlineMarks() {
        String json = "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":["
                + "{\"type\":\"text\",\"text\":\"重点\",\"marks\":[{\"type\":\"bold\"}]},"
                + "{\"type\":\"text\",\"text\":\"代码\",\"marks\":[{\"type\":\"code\"}]}"
                + "]}]}";
        String md = service.toMarkdown(json);
        String html = service.toHtml(json);

        assertTrue(md.contains("**重点**"), md);
        assertTrue(md.contains("`代码`"), md);
        assertTrue(html.contains("<strong>重点</strong>"), html);
        assertTrue(html.contains("<code>代码</code>"), html);
    }
}
