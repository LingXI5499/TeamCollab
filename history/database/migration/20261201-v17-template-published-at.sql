-- v17：补齐首批模板的发布时间，避免平台模板列表出现“已发布但发布时间为空”
UPDATE project_template
SET published_at = '2026-10-01 10:00:00',
    published_by = 1,
    update_time = NOW()
WHERE publish_status = 'PUBLISHED'
  AND published_at IS NULL;
