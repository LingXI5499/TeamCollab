-- v16：修正受邀成员的部门文案，避免与团队身份口径混淆
UPDATE tenant_member
SET dept = '外部协作 · 受邀中',
    update_time = NOW()
WHERE email = 'jiang.ning@xingzhou.com'
  AND seat_status = 'INVITED'
  AND dept LIKE '%只读%';
