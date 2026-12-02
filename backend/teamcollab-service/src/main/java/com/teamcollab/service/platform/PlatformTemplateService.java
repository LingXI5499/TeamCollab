package com.teamcollab.service.platform;

import com.teamcollab.dto.PlatformTemplateSaveDTO;
import com.teamcollab.pojo.vo.PlatformTemplateVO;
import com.teamcollab.result.PageResult;

// 平台模板版本管理：团队只读已发布版本，平台维护草稿与发布
public interface PlatformTemplateService {

    PageResult<PlatformTemplateVO> templates(String keyword, String publishStatus, int page, int size);

    PlatformTemplateVO detail(Long id);

    PlatformTemplateVO createVersion(Long id);

    PlatformTemplateVO saveDraft(Long id, PlatformTemplateSaveDTO request);

    PlatformTemplateVO publish(Long id);

    PlatformTemplateVO offline(Long id);
}
