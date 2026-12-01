package com.teamcollab.service.doc.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.context.LoginUser;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.DocCommentCreateDTO;
import com.teamcollab.dto.DocCreateDTO;
import com.teamcollab.dto.DocPublishDTO;
import com.teamcollab.dto.DocSaveDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.doc.ProjectDocCommentMapper;
import com.teamcollab.mapper.doc.ProjectDocMapper;
import com.teamcollab.mapper.doc.ProjectDocVersionMapper;
import com.teamcollab.pojo.entity.ProjectDocCommentEntity;
import com.teamcollab.pojo.entity.ProjectDocEntity;
import com.teamcollab.pojo.entity.ProjectDocVersionEntity;
import com.teamcollab.service.audit.AuditLogService;
import com.teamcollab.service.doc.DocIndexService;
import com.teamcollab.service.doc.DocService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.DocCommentVO;
import com.teamcollab.vo.DocDetailVO;
import com.teamcollab.vo.DocSaveResultVO;
import com.teamcollab.vo.DocSearchItemVO;
import com.teamcollab.vo.DocTreeVO;
import com.teamcollab.vo.DocVersionVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

// 协作文档服务实现。
// 关键点：
//   1) 草稿保存用 version 乐观锁：协同走 Yjs 不冲突，但"整篇覆盖保存"仍要挡住
//   2) 发布才写版本表，草稿不写，否则一天能刷出上百个版本
//   3) 文档树、检索、导出全部先按 project_id 过滤，权限在应用层二次校验
//
// 待补：项目成员校验属于线 2 的 project 模块（当前未交付）。
// 现在只做了"租户隔离 + 权限码"，同一租户内跨项目阅读的拦截要等成员校验接上。
@Service
public class DocServiceImpl implements DocService {

    private static final Logger log = LoggerFactory.getLogger(DocServiceImpl.class);

    // diff 的最大行数：超过后只给统计，避免一次 diff 把接口拖死
    private static final int MAX_DIFF_LINES = 3000;
    // 版本列表默认条数
    private static final int DEFAULT_VERSION_LIMIT = 20;

    private final ProjectDocMapper docMapper;
    private final ProjectDocVersionMapper versionMapper;
    private final ProjectDocCommentMapper commentMapper;
    private final DocIndexService indexService;
    private final AuditLogService auditLogService;
    private final IdGenerator idGenerator;
    private final ObjectMapper objectMapper;

    public DocServiceImpl(ProjectDocMapper docMapper,
                          ProjectDocVersionMapper versionMapper,
                          ProjectDocCommentMapper commentMapper,
                          DocIndexService indexService,
                          AuditLogService auditLogService,
                          IdGenerator idGenerator,
                          ObjectMapper objectMapper) {
        this.docMapper = docMapper;
        this.versionMapper = versionMapper;
        this.commentMapper = commentMapper;
        this.indexService = indexService;
        this.auditLogService = auditLogService;
        this.idGenerator = idGenerator;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<DocTreeVO> tree(Long projectId) {
        List<ProjectDocEntity> rows = docMapper.selectTreeByProject(projectId);
        List<DocTreeVO> items = new ArrayList<>(rows.size());
        for (ProjectDocEntity row : rows) {
            DocTreeVO vo = new DocTreeVO();
            BeanUtils.copyProperties(row, vo);
            items.add(vo);
        }
        return items;
    }

    @Override
    public DocDetailVO detail(Long docId) {
        ProjectDocEntity doc = requireDoc(docId);
        DocDetailVO vo = new DocDetailVO();
        BeanUtils.copyProperties(doc, vo, "contentJson");
        // content_json 以结构化 JSON 返回，前端编辑器直接用
        vo.setContentJson(parseJson(doc.getContentJson()));
        vo.setOpenComments(commentMapper.countOpen(docId));
        return vo;
    }

    @Override
    public void assertAccessible(Long docId) {
        // 复用 requireDoc：带租户隔离，跨租户文档这里直接 404
        requireDoc(docId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocDetailVO create(Long projectId, DocCreateDTO dto) {
        Long parentId = dto.getParentId() == null ? 0L : dto.getParentId();
        // 同级重名直接拒：uk_doc_title 会报错，但提前给友好提示
        if (docMapper.countByTitle(projectId, parentId, dto.getTitle(), null) > 0) {
            throw BusinessException.conflict("同级目录下已存在同名文档");
        }

        String json = toJson(dto.getContentJson());
        ProjectDocEntity doc = new ProjectDocEntity();
        doc.setId(idGenerator.nextId());
        doc.setTenantId(UserContext.tenantId());
        doc.setProjectId(projectId);
        doc.setParentId(parentId);
        doc.setTitle(dto.getTitle());
        doc.setContentJson(json);
        doc.setContentMd(indexService.toMarkdown(json));
        doc.setContentHtml(indexService.toHtml(json));
        doc.setStatus("DRAFT");
        doc.setVersionNo(1);
        doc.setEditorId(currentEditorId());
        doc.setSortNo(100);

        try {
            docMapper.insert(doc);
        } catch (DuplicateKeyException e) {
            throw BusinessException.conflict("同级目录下已存在同名文档");
        }
        auditLogService.success("DOC_CREATE", "DOC", doc.getId(), "新建文档：" + doc.getTitle());
        return detail(doc.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocSaveResultVO saveDraft(Long docId, DocSaveDTO dto) {
        ProjectDocEntity doc = requireDoc(docId);
        String json = toJson(dto.getContentJson());
        // 派生内容随正文一起更新，检索与导出立刻能看到最新内容
        String md = indexService.toMarkdown(json);
        String html = indexService.toHtml(json);

        int rows = docMapper.updateDraft(docId, json, md, html, currentEditorId(), dto.getVersion());
        if (rows == 0) {
            // 乐观锁冲突：前端应提示"文档已被他人修改"，并给出重新加载入口
            throw BusinessException.conflict("文档已被他人修改（当前版本 " + doc.getVersionNo()
                    + "），请刷新后重新编辑");
        }
        DocSaveResultVO vo = new DocSaveResultVO();
        vo.setVersion(dto.getVersion() + 1);
        vo.setSavedAt(LocalDateTime.now());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocVersionVO publish(Long docId, DocPublishDTO dto) {
        ProjectDocEntity doc = requireDoc(docId);
        int nextVersion = (doc.getVersionNo() == null ? 1 : doc.getVersionNo()) + 1;

        int rows = docMapper.publish(docId, doc.getTitle(), doc.getContentJson(),
                doc.getContentMd(), doc.getContentHtml(), currentEditorId(), doc.getVersionNo());
        if (rows == 0) {
            throw BusinessException.conflict("文档已被他人修改，请刷新后重新发布");
        }

        ProjectDocVersionEntity version = new ProjectDocVersionEntity();
        version.setId(idGenerator.nextId());
        version.setTenantId(doc.getTenantId());
        version.setDocId(docId);
        version.setVersionNo(nextVersion);
        version.setTitle(doc.getTitle());
        version.setContentJson(doc.getContentJson());
        version.setContentMd(doc.getContentMd());
        version.setEditorId(currentEditorId());
        version.setChangeNote(dto.getChangeNote());
        versionMapper.insert(version);

        auditLogService.success("DOC_PUBLISH", "DOC", docId,
                "发布文档 " + doc.getTitle() + "，版本 " + nextVersion);
        DocVersionVO vo = new DocVersionVO();
        BeanUtils.copyProperties(version, vo);
        return vo;
    }

    @Override
    public List<DocVersionVO> versions(Long docId, Integer from, Integer to, int limit) {
        requireDoc(docId);
        // 带 from/to 时返回单条 diff 结果
        if (from != null && to != null) {
            ProjectDocVersionEntity fromVersion = versionMapper.selectByDocAndVersion(docId, from);
            ProjectDocVersionEntity toVersion = versionMapper.selectByDocAndVersion(docId, to);
            if (fromVersion == null || toVersion == null) {
                throw BusinessException.notFound("指定版本不存在");
            }
            DocVersionVO vo = new DocVersionVO();
            BeanUtils.copyProperties(toVersion, vo);
            vo.setDiff(diff(fromVersion.getContentMd(), toVersion.getContentMd()));
            return List.of(vo);
        }

        List<ProjectDocVersionEntity> rows = versionMapper.selectList(docId,
                limit <= 0 ? DEFAULT_VERSION_LIMIT : Math.min(limit, 100));
        List<DocVersionVO> items = new ArrayList<>(rows.size());
        for (ProjectDocVersionEntity row : rows) {
            DocVersionVO vo = new DocVersionVO();
            BeanUtils.copyProperties(row, vo);
            items.add(vo);
        }
        return items;
    }

    @Override
    public List<DocCommentVO> comments(Long docId) {
        requireDoc(docId);
        List<ProjectDocCommentEntity> rows = commentMapper.selectByDoc(docId);
        List<DocCommentVO> items = new ArrayList<>(rows.size());
        for (ProjectDocCommentEntity row : rows) {
            DocCommentVO vo = new DocCommentVO();
            BeanUtils.copyProperties(row, vo);
            items.add(vo);
        }
        return items;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocCommentVO addComment(Long docId, DocCommentCreateDTO dto) {
        ProjectDocEntity doc = requireDoc(docId);
        ProjectDocCommentEntity comment = new ProjectDocCommentEntity();
        comment.setId(idGenerator.nextId());
        comment.setTenantId(doc.getTenantId());
        comment.setDocId(docId);
        comment.setBlockId(dto.getBlockId());
        comment.setAuthorId(currentEditorId());
        comment.setContent(dto.getContent());
        comment.setReplyToId(dto.getReplyToId());
        comment.setResolved(0);
        commentMapper.insert(comment);

        DocCommentVO vo = new DocCommentVO();
        BeanUtils.copyProperties(comment, vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocCommentVO resolveComment(Long docId, Long commentId, boolean resolved) {
        requireDoc(docId);
        ProjectDocCommentEntity comment = commentMapper.selectById(commentId);
        if (comment == null || !docId.equals(comment.getDocId())) {
            throw BusinessException.notFound("评论不存在");
        }
        commentMapper.updateResolved(commentId, resolved ? 1 : 0, currentEditorId());
        ProjectDocCommentEntity updated = commentMapper.selectById(commentId);
        DocCommentVO vo = new DocCommentVO();
        BeanUtils.copyProperties(updated, vo);
        return vo;
    }

    @Override
    public List<DocSearchItemVO> search(Long projectId, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        List<ProjectDocEntity> rows = docMapper.search(projectId, keyword.trim(), 50);
        List<DocSearchItemVO> items = new ArrayList<>(rows.size());
        for (ProjectDocEntity row : rows) {
            DocSearchItemVO vo = new DocSearchItemVO();
            vo.setId(row.getId());
            vo.setProjectId(row.getProjectId());
            vo.setTitle(row.getTitle());
            vo.setVersionNo(row.getVersionNo());
            vo.setHighlight(buildHighlight(row.getContentMd(), keyword.trim()));
            items.add(vo);
        }
        return items;
    }

    @Override
    public byte[] exportMarkdown(Long docId) {
        ProjectDocEntity doc = requireDoc(docId);
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(doc.getTitle()).append("\n\n");
        // 优先用派生正文；为空时现场从块结构算一次，保证导出的不是空文件
        String md = doc.getContentMd();
        if (md == null || md.isBlank()) {
            md = indexService.toMarkdown(doc.getContentJson());
        }
        sb.append(md);
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public byte[] exportProjectZip(Long projectId) {
        List<ProjectDocEntity> rows = docMapper.selectTreeByProject(projectId);
        // 用 id → 标题 的映射还原目录结构，zip 里保留"父目录/子文档.md"
        Map<Long, String> pathById = new HashMap<>();
        Map<Long, Long> parentById = new HashMap<>();
        for (ProjectDocEntity row : rows) {
            parentById.put(row.getId(), row.getParentId());
            pathById.put(row.getId(), row.getTitle());
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            for (ProjectDocEntity row : rows) {
                String path = buildPath(row.getId(), pathById, parentById);
                String md = row.getContentMd();
                if (md == null || md.isBlank()) {
                    md = indexService.toMarkdown(row.getContentJson());
                }
                zip.putNextEntry(new ZipEntry(path + ".md"));
                zip.write(("# " + row.getTitle() + "\n\n" + md).getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        } catch (Exception e) {
            throw new IllegalStateException("导出文档库失败", e);
        }
        return out.toByteArray();
    }

    // ---- 内部方法 ----

    // 递归拼路径，最多回溯 20 层，防止脏数据造成死循环
    private String buildPath(Long id, Map<Long, String> pathById, Map<Long, Long> parentById) {
        List<String> segments = new ArrayList<>();
        Long current = id;
        int guard = 0;
        while (current != null && current != 0L && guard++ < 20) {
            String title = pathById.get(current);
            if (title == null) {
                break;
            }
            segments.add(0, sanitize(title));
            current = parentById.get(current);
        }
        return String.join("/", segments);
    }

    // 文件名去掉路径分隔符等非法字符
    private String sanitize(String name) {
        return name.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    private ProjectDocEntity requireDoc(Long docId) {
        ProjectDocEntity doc = docMapper.selectById(docId);
        if (doc == null) {
            throw BusinessException.notFound("文档不存在");
        }
        return doc;
    }

    private Long currentEditorId() {
        LoginUser user = UserContext.require();
        return user.isPlatformAdmin() ? user.getPrincipalId() : user.getTenantMemberId();
    }

    private String toJson(Object content) {
        if (content == null) {
            return null;
        }
        // 前端可能直接传对象，也可能是已经序列化好的字符串，两种都兼容
        if (content instanceof String) {
            return (String) content;
        }
        try {
            return objectMapper.writeValueAsString(content);
        } catch (Exception e) {
            throw BusinessException.badRequest("文档内容不是合法的 JSON 结构");
        }
    }

    private Object parseJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            return node;
        } catch (Exception e) {
            log.warn("文档内容不是合法 JSON，按原文返回：{}", e.getMessage());
            return json;
        }
    }

    // 检索摘要：截命中位置前后各 30 字，命中词包 <b>
    private String buildHighlight(String text, String keyword) {
        if (text == null || text.isBlank()) {
            return "";
        }
        int index = text.indexOf(keyword);
        if (index < 0) {
            return text.length() <= 60 ? text : text.substring(0, 60) + "…";
        }
        int start = Math.max(0, index - 30);
        int end = Math.min(text.length(), index + keyword.length() + 30);
        String prefix = start > 0 ? "…" : "";
        String suffix = end < text.length() ? "…" : "";
        return prefix + text.substring(start, index) + "<b>" + keyword + "</b>"
                + text.substring(index + keyword.length(), end) + suffix;
    }

    // 行级 diff：LCS 动态规划，输出带 +/-/空格 前缀的行
    private List<String> diff(String fromText, String toText) {
        String[] fromLines = (fromText == null ? "" : fromText).split("\n", -1);
        String[] toLines = (toText == null ? "" : toText).split("\n", -1);
        if (fromLines.length > MAX_DIFF_LINES || toLines.length > MAX_DIFF_LINES) {
            return List.of("文档过长，仅提示有变更：" + fromLines.length + " 行 → " + toLines.length + " 行");
        }

        int n = fromLines.length;
        int m = toLines.length;
        int[][] lcs = new int[n + 1][m + 1];
        for (int i = n - 1; i >= 0; i--) {
            for (int j = m - 1; j >= 0; j--) {
                lcs[i][j] = fromLines[i].equals(toLines[j])
                        ? lcs[i + 1][j + 1] + 1
                        : Math.max(lcs[i + 1][j], lcs[i][j + 1]);
            }
        }

        List<String> result = new ArrayList<>();
        int i = 0;
        int j = 0;
        while (i < n && j < m) {
            if (fromLines[i].equals(toLines[j])) {
                result.add("  " + fromLines[i]);
                i++;
                j++;
            } else if (lcs[i + 1][j] >= lcs[i][j + 1]) {
                result.add("- " + fromLines[i]);
                i++;
            } else {
                result.add("+ " + toLines[j]);
                j++;
            }
        }
        while (i < n) {
            result.add("- " + fromLines[i++]);
        }
        while (j < m) {
            result.add("+ " + toLines[j++]);
        }
        return result;
    }
}
