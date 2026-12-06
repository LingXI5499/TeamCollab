package com.teamcollab.service.doc.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.mapper.doc.ProjectDocMapper;
import com.teamcollab.pojo.entity.ProjectDocEntity;
import com.teamcollab.service.doc.DocIndexService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

// 文档派生内容生成。
// 输入是 ProseMirror/Tiptap 的块结构，输出 Markdown 与 HTML：
//   - Markdown 用于检索（content_md）、版本 diff、单篇导出
//   - HTML 用于只读渲染（content_html）
// 一次遍历同时产出两种格式：结构判断只写一遍，避免两边口径走偏。
// 坏 JSON 不抛异常：派生失败只会让检索变差，不该让保存/发布失败；
// 但会打 error 日志并保留原文，重算入口随时能把内容补回来。
@Service
public class DocIndexServiceImpl implements DocIndexService {

    private static final Logger log = LoggerFactory.getLogger(DocIndexServiceImpl.class);

    private final ProjectDocMapper docMapper;
    private final ObjectMapper objectMapper;

    public DocIndexServiceImpl(ProjectDocMapper docMapper, ObjectMapper objectMapper) {
        this.docMapper = docMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public void refreshDerived(Long docId) {
        ProjectDocEntity doc = docMapper.selectById(docId);
        if (doc == null) {
            log.warn("派生内容刷新时文档不存在 docId={}", docId);
            return;
        }
        String json = doc.getContentJson();
        String md = toMarkdown(json);
        String html = toHtml(json);
        docMapper.updateDerived(docId, md, html);
    }

    @Override
    public String toMarkdown(String contentJson) {
        Renderer renderer = new Renderer();
        walk(parse(contentJson), renderer, false);
        return renderer.md.toString().trim();
    }

    @Override
    public String toHtml(String contentJson) {
        Renderer renderer = new Renderer();
        walk(parse(contentJson), renderer, true);
        return renderer.html.toString().trim();
    }

    private JsonNode parse(String contentJson) {
        if (contentJson == null || contentJson.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(contentJson);
        } catch (Exception e) {
            log.error("文档块结构无法解析，派生内容置空：{}", e.getMessage());
            return null;
        }
    }

    // 统一遍历：md 与 html 两个 builder 同步写，结构判断只做一次
    private void walk(JsonNode node, Renderer out, boolean html) {
        if (node == null || node.isMissingNode()) {
            return;
        }
        if (node.isArray()) {
            for (JsonNode child : node) {
                walk(child, out, html);
            }
            return;
        }
        String type = node.hasNonNull("type") ? node.get("type").asText() : "";
        switch (type) {
            case "doc":
                walk(node.get("content"), out, html);
                break;
            case "heading": {
                int level = node.has("attrs") && node.get("attrs").hasNonNull("level")
                        ? node.get("attrs").get("level").asInt(1) : 1;
                out.md.append("#".repeat(Math.min(Math.max(level, 1), 6))).append(' ');
                out.html.append("<h").append(level).append('>');
                walkInline(node.get("content"), out);
                out.html.append("</h").append(level).append(">\n");
                out.md.append("\n\n");
                break;
            }
            case "paragraph":
                out.html.append("<p>");
                walkInline(node.get("content"), out);
                out.html.append("</p>\n");
                out.md.append("\n\n");
                break;
            case "bulletList":
                walkList(node, out, false);
                break;
            case "orderedList":
                walkList(node, out, true);
                break;
            case "listItem":
                walk(node.get("content"), out, html);
                break;
            case "blockquote":
                out.html.append("<blockquote>\n");
                walk(node.get("content"), out, html);
                out.html.append("</blockquote>\n");
                break;
            case "codeBlock": {
                String code = plainText(node);
                out.md.append("```\n").append(code).append("\n```\n\n");
                out.html.append("<pre><code>").append(escape(code)).append("</code></pre>\n");
                break;
            }
            case "horizontalRule":
                out.md.append("---\n\n");
                out.html.append("<hr/>\n");
                break;
            case "hardBreak":
                out.md.append("\n");
                out.html.append("<br/>");
                break;
            case "table":
                walkTable(node, out);
                break;
            case "image": {
                String src = attr(node, "src");
                String alt = attr(node, "alt");
                out.md.append("![").append(alt).append("](").append(src).append(")\n");
                out.html.append("<img src=\"").append(escape(src)).append("\" alt=\"")
                        .append(escape(alt)).append("\"/>\n");
                break;
            }
            case "text":
                appendText(node, out);
                break;
            default:
                // 未知块（如 mention / emoji）按内联内容透传，不丢内容
                if (node.has("content")) {
                    walkInline(node.get("content"), out);
                }
                break;
        }
    }

    // 内联内容：文本、加粗、斜体、行内代码、链接
    private void walkInline(JsonNode node, Renderer out) {
        if (node == null || node.isMissingNode()) {
            return;
        }
        if (node.isArray()) {
            for (JsonNode child : node) {
                walkInline(child, out);
            }
            return;
        }
        String type = node.hasNonNull("type") ? node.get("type").asText() : "";
        if (!"text".equals(type)) {
            if (node.has("content")) {
                walkInline(node.get("content"), out);
            } else if ("mention".equals(type)) {
                String label = "@" + attr(node, "label");
                out.md.append(label);
                out.html.append(escape(label));
            }
            return;
        }
        appendText(node, out);
    }

    private void appendText(JsonNode node, Renderer out) {
        String text = node.hasNonNull("text") ? node.get("text").asText() : "";
        boolean bold = hasMark(node, "bold");
        boolean italic = hasMark(node, "italic");
        boolean code = hasMark(node, "code");

        if (code) {
            out.md.append('`').append(text).append('`');
            out.html.append("<code>").append(escape(text)).append("</code>");
            return;
        }
        if (bold) {
            out.md.append("**").append(text).append("**");
            out.html.append("<strong>");
        }
        if (italic) {
            out.md.append('*').append(text).append('*');
            out.html.append("<em>");
        }
        // md 里普通文本直接写；html 必须转义，否则用户输入会被当成标签
        if (!bold && !italic) {
            out.md.append(text);
        }
        out.html.append(escape(text));
        if (italic) {
            out.html.append("</em>");
        }
        if (bold) {
            out.html.append("</strong>");
        }
    }

    private void walkList(JsonNode node, Renderer out, boolean ordered) {
        out.html.append(ordered ? "<ol>\n" : "<ul>\n");
        JsonNode items = node.get("content");
        int index = 1;
        if (items != null && items.isArray()) {
            for (JsonNode item : items) {
                String prefix = ordered ? index++ + ". " : "- ";
                out.md.append(prefix);
                out.html.append("<li>");
                // listItem 里通常包着 paragraph，这里直接取纯文本避免嵌套格式混乱
                String text = plainText(item).trim();
                out.md.append(text).append('\n');
                out.html.append(escape(text)).append("</li>\n");
            }
        }
        out.md.append('\n');
        out.html.append(ordered ? "</ol>\n" : "</ul>\n");
    }

    private void walkTable(JsonNode node, Renderer out) {
        JsonNode rows = node.get("content");
        out.html.append("<table>\n");
        if (rows != null && rows.isArray()) {
            boolean first = true;
            for (JsonNode row : rows) {
                JsonNode cells = row.get("content");
                out.md.append("| ");
                out.html.append("<tr>");
                if (cells != null && cells.isArray()) {
                    for (JsonNode cell : cells) {
                        String text = plainText(cell).trim();
                        out.md.append(text).append(" | ");
                        out.html.append("<td>").append(escape(text)).append("</td>");
                    }
                }
                out.md.append('\n');
                out.html.append("</tr>\n");
                // 表头分隔行：Markdown 表格语法需要，列数从首行单元格数来
                if (first) {
                    int columns = cells == null ? 0 : cells.size();
                    out.md.append("|");
                    for (int i = 0; i < columns; i++) {
                        out.md.append(" --- |");
                    }
                    out.md.append('\n');
                    first = false;
                }
            }
        }
        out.md.append('\n');
        out.html.append("</table>\n");
    }

    // 取节点下所有 text 拼接，用于列表项、表格单元格这类"只要文字"的场景
    private String plainText(JsonNode node) {
        if (node == null || node.isMissingNode()) {
            return "";
        }
        if (node.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode child : node) {
                sb.append(plainText(child));
            }
            return sb.toString();
        }
        if ("text".equals(node.hasNonNull("type") ? node.get("type").asText() : "")) {
            return node.hasNonNull("text") ? node.get("text").asText() : "";
        }
        return node.has("content") ? plainText(node.get("content")) : "";
    }

    private boolean hasMark(JsonNode node, String markType) {
        JsonNode marks = node.get("marks");
        if (marks == null || !marks.isArray()) {
            return false;
        }
        for (JsonNode mark : marks) {
            if (markType.equals(mark.hasNonNull("type") ? mark.get("type").asText() : "")) {
                return true;
            }
        }
        return false;
    }

    private String attr(JsonNode node, String name) {
        if (node.has("attrs") && node.get("attrs").hasNonNull(name)) {
            return node.get("attrs").get(name).asText();
        }
        return "";
    }

    // HTML 转义：文档内容可能包含用户输入的尖括号，不转义会变成 XSS
    private String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    // 双 builder：一次遍历同时产出 Markdown 与 HTML
    private static class Renderer {
        private final StringBuilder md = new StringBuilder();
        private final StringBuilder html = new StringBuilder();
    }
}
