-- 企业微信集成：成员同步免登录
-- wecom_userid：企业微信成员 UserID，用于免登录与通讯录同步绑定
-- source：账号来源，LOCAL=本地注册，WECOM=企业微信同步
-- 企业微信成员无本地密码，password_hash 允许为空
ALTER TABLE sys_user ADD COLUMN wecom_userid VARCHAR(64);
ALTER TABLE sys_user ADD COLUMN source VARCHAR(20) NOT NULL DEFAULT 'LOCAL';
CREATE UNIQUE INDEX uk_sys_user_wecom ON sys_user (wecom_userid);
ALTER TABLE sys_user MODIFY COLUMN password_hash VARCHAR(100) NULL;
