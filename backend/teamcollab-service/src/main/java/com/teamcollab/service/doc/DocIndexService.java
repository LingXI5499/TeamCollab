package com.teamcollab.service.doc;

// 文档索引派生服务。
// content_json 是唯一真相，content_md / content_html 都是派生结果：
//   1) 保存草稿/发布时同步派生一次
//   2) MQ 的 SearchSyncListener 收到 doc.* 事件后再派生一次（兜底与异步补算）
// 派生结果可随时清空重建，不承担"唯一真相"的角色。
public interface DocIndexService {

    // 从 content_json 重新生成 content_md 与 content_html，并落库
    void refreshDerived(Long docId);

    // 纯计算：块结构 → Markdown 文本（导出与检索用）
    String toMarkdown(String contentJson);

    // 纯计算：块结构 → HTML（编辑器只读视图用）
    String toHtml(String contentJson);
}
