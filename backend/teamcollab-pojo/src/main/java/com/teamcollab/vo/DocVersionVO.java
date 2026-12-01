package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

// 文档版本出参。带 from/to 查询时同时返回行级 diff。
@Data
public class DocVersionVO {

    private Long id;

    private Integer versionNo;

    private String title;

    private Long editorId;

    private String changeNote;

    private LocalDateTime createTime;

    // 行级 diff（from → to），只有指定 from/to 时才有值
    private List<String> diff;
}
