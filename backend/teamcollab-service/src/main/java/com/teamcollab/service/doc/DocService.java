package com.teamcollab.service.doc;

import com.teamcollab.dto.DocCommentCreateDTO;
import com.teamcollab.dto.DocCreateDTO;
import com.teamcollab.dto.DocPublishDTO;
import com.teamcollab.dto.DocSaveDTO;
import com.teamcollab.vo.DocCommentVO;
import com.teamcollab.vo.DocDetailVO;
import com.teamcollab.vo.DocSaveResultVO;
import com.teamcollab.vo.DocSearchItemVO;
import com.teamcollab.vo.DocTreeVO;
import com.teamcollab.vo.DocVersionVO;

import java.util.List;

// 协作文档服务。
// 三条语义边界（写代码前必须先分清）：
//   1) content_json 是唯一真相，content_md / content_html 都是派生可重建
//   2) 只有"发布"落 project_doc_version，草稿保存只更新正文与版本号
//   3) 文档不可跨项目移动：树形结构的 project_id 建好就不再变
public interface DocService {

    // 文档树（扁平返回，前端组树），不含正文
    List<DocTreeVO> tree(Long projectId);

    DocDetailVO detail(Long docId);

    // 协同前的访问校验：文档必须存在且属于当前租户，否则抛 404
    void assertAccessible(Long docId);

    DocDetailVO create(Long projectId, DocCreateDTO dto);

    // 保存草稿：带 version 乐观锁，冲突返回 409
    DocSaveResultVO saveDraft(Long docId, DocSaveDTO dto);

    // 发布：落历史版本，version_no + 1
    DocVersionVO publish(Long docId, DocPublishDTO dto);

    // 版本列表；同时给 from/to 时返回两者的行级 diff
    List<DocVersionVO> versions(Long docId, Integer from, Integer to, int limit);

    List<DocCommentVO> comments(Long docId);

    DocCommentVO addComment(Long docId, DocCommentCreateDTO dto);

    DocCommentVO resolveComment(Long docId, Long commentId, boolean resolved);

    // 按项目隔离的全文检索（标题 + 派生正文）
    List<DocSearchItemVO> search(Long projectId, String keyword);

    // 单篇导出为 Markdown 字节
    byte[] exportMarkdown(Long docId);

    // 整库导出为 zip（保留目录结构），供导出中心调用
    byte[] exportProjectZip(Long projectId);
}
