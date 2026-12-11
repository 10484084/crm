package com.anfu.crm.module.wecom.service;

import com.anfu.crm.common.enums.UserRole;
import com.anfu.crm.common.enums.UserStatus;
import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.config.CrmProperties;
import com.anfu.crm.module.auth.dto.AuthResult;
import com.anfu.crm.module.auth.service.AuthService;
import com.anfu.crm.module.user.entity.SysUser;
import com.anfu.crm.module.user.mapper.SysUserMapper;
import com.anfu.crm.module.user.service.UserService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 企业微信成员自动建号、免登录与离职处理。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WeComService {

    private static final String SOURCE_WECOM = "WECOM";

    private final CrmProperties properties;
    private final SysUserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;
    private final WeComClient client;
    private final WeComCrypto crypto;
    private final AuthService authService;
    private final UserService userService;

    public record SyncResult(int total, int created, int updated, int skipped, String message) {
    }

    public record Status(boolean enabled, boolean contactConfigured, boolean oauthConfigured,
                         boolean callbackConfigured) {
    }

    private enum Upsert { CREATED, UPDATED, SKIPPED }

    public Status status() {
        CrmProperties.Wecom wecom = properties.getWecom();
        return new Status(wecom.isEnabled(),
                StringUtils.hasText(wecom.getContactSecret()),
                StringUtils.hasText(wecom.getCorpId()) && StringUtils.hasText(wecom.getAgentId())
                        && StringUtils.hasText(wecom.getSecret()),
                StringUtils.hasText(wecom.getCallbackToken()) && StringUtils.hasText(wecom.getCallbackAesKey()));
    }

    public String sendTestMessage(String userid) {
        CrmProperties.Wecom wecom = properties.getWecom();
        if (!wecom.isEnabled()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "企业微信集成未启用");
        }
        if (!StringUtils.hasText(userid)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该账号尚未绑定企业微信 UserID");
        }
        client.sendTextToUser(userid, "【安付 CRM】消息推送测试\n发送时间："
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                + "\n收到这条消息说明个人企微推送已开通。");
        return "发送成功";
    }

    public String authorizeUrl(String redirectPath) {
        CrmProperties.Wecom wecom = properties.getWecom();
        if (!wecom.isEnabled()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "企业微信集成未启用");
        }
        if (!StringUtils.hasText(wecom.getCorpId()) || !StringUtils.hasText(wecom.getAgentId())
                || !StringUtils.hasText(wecom.getSecret())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "企业微信免登录参数未配置完整");
        }
        String callback = trimSlash(wecom.getPublicBaseUrl()) + "/api/public/wecom/oauth/callback";
        return "https://open.weixin.qq.com/connect/oauth2/authorize?appid=" + encode(wecom.getCorpId())
                + "&redirect_uri=" + encode(callback)
                + "&response_type=code&scope=snsapi_base"
                + "&state=" + encode(redirectPath)
                + "&agentid=" + encode(wecom.getAgentId())
                + "#wechat_redirect";
    }

    @Transactional
    public AuthResult loginByCode(String code) {
        CrmProperties.Wecom wecom = properties.getWecom();
        if (!wecom.isEnabled()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "企业微信集成未启用");
        }
        String userid = client.resolveUseridByCode(code);
        SysUser user = findByWecomUserid(userid);
        if (user == null) {
            WeComClient.WeComUser detail;
            try {
                detail = client.getUser(userid);
            } catch (RuntimeException ex) {
                log.warn("获取企业微信成员详情失败，使用最小信息建号: {}", ex.getMessage());
                detail = new WeComClient.WeComUser(userid, "企微成员" + suffix(userid), null);
            }
            upsert(detail);
            user = findByWecomUserid(userid);
        }
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "未找到对应的企业微信成员账号，请联系管理员");
        }
        return authService.loginAs(user);
    }

    @Scheduled(cron = "0 */30 * * * *", zone = "Asia/Shanghai")
    @Transactional
    public void scheduledSync() {
        CrmProperties.Wecom wecom = properties.getWecom();
        if (!wecom.isEnabled() || !StringUtils.hasText(wecom.getContactSecret())) {
            return;
        }
        try {
            log.info("企业微信通讯录同步：{}", syncAll());
        } catch (RuntimeException ex) {
            log.warn("企业微信通讯录同步失败: {}", ex.getMessage());
        }
    }

    @Transactional
    public SyncResult syncAll() {
        CrmProperties.Wecom wecom = properties.getWecom();
        if (!wecom.isEnabled()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "企业微信集成未启用");
        }
        if (!StringUtils.hasText(wecom.getContactSecret())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "未配置企业微信通讯录同步 Secret");
        }
        List<WeComClient.WeComUser> members = client.listUsers();
        int created = 0;
        int updated = 0;
        int skipped = 0;
        for (WeComClient.WeComUser member : members) {
            if (!StringUtils.hasText(member.userid())) {
                skipped++;
                continue;
            }
            switch (upsert(member)) {
                case CREATED -> created++;
                case UPDATED -> updated++;
                default -> skipped++;
            }
        }
        int frozen = 0;
        if (!members.isEmpty()) {
            java.util.Set<String> memberIds = new java.util.HashSet<>();
            for (WeComClient.WeComUser member : members) {
                memberIds.add(member.userid());
            }
            List<SysUser> boundSales = userMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                    .eq(SysUser::getRole, UserRole.SALES.name())
                    .eq(SysUser::getStatus, UserStatus.ACTIVE.name())
                    .isNotNull(SysUser::getWecomUserid));
            for (SysUser bound : boundSales) {
                if (!memberIds.contains(bound.getWecomUserid()) && freezeAndTransfer(bound.getWecomUserid())) {
                    frozen++;
                }
            }
        }
        SyncResult result = new SyncResult(members.size(), created, updated, skipped,
                "同步完成：新增 " + created + " 人，更新 " + updated + " 人，跳过 " + skipped + " 人"
                        + (frozen > 0 ? "，冻结并转交 " + frozen + " 人" : ""));
        log.info(result.message());
        return result;
    }

    public String verifyCallback(String signature, String timestamp, String nonce, String echostr) {
        CrmProperties.Wecom wecom = requireCallbackConfig();
        if (!crypto.verify(wecom.getCallbackToken(), signature, timestamp, nonce, echostr)) {
            throw new BizException(ErrorCode.FORBIDDEN, "企业微信回调签名校验失败");
        }
        return crypto.decrypt(wecom.getCallbackAesKey(), echostr, wecom.getCorpId());
    }

    @Transactional
    public String handleCallback(String signature, String timestamp, String nonce, String body) {
        CrmProperties.Wecom wecom = requireCallbackConfig();
        String encrypt = tag(body, "Encrypt");
        if (!StringUtils.hasText(encrypt)) {
            return "success";
        }
        if (!crypto.verify(wecom.getCallbackToken(), signature, timestamp, nonce, encrypt)) {
            throw new BizException(ErrorCode.FORBIDDEN, "企业微信回调签名校验失败");
        }
        String xml = crypto.decrypt(wecom.getCallbackAesKey(), encrypt, wecom.getCorpId());
        String changeType = tag(xml, "ChangeType");
        String userid = tag(xml, "UserID");
        try {
            if (!StringUtils.hasText(userid)) {
                return "success";
            }
            if ("delete_user".equals(changeType)) {
                freezeAndTransfer(userid);
            } else if ("create_user".equals(changeType) || "update_user".equals(changeType)) {
                upsert(client.getUser(userid));
            }
        } catch (RuntimeException ex) {
            log.warn("处理企业微信通讯录回调失败 userid={} type={}: {}", userid, changeType, ex.getMessage());
        }
        return "success";
    }

    @Transactional
    public boolean freezeAndTransfer(String userid) {
        SysUser user = findByWecomUserid(userid);
        if (user == null) {
            return false;
        }
        if (UserRole.ADMIN.name().equals(user.getRole())) {
            log.warn("企业微信成员关联的是管理员账号，离职事件已跳过 userid={}", userid);
            return false;
        }
        int tokenVersion = (user.getTokenVersion() == null ? 0 : user.getTokenVersion()) + 1;
        LocalDateTime now = LocalDateTime.now();
        jdbcTemplate.update("UPDATE sys_user SET status = ?, token_version = ?, updated_at = ? WHERE id = ?",
                UserStatus.FROZEN.name(), tokenVersion, now, user.getId());
        Long adminId = userService.transferBusinessData(user.getId());
        if (adminId != null) {
            log.info("企业微信成员离职：已冻结账号 {} 并将客户/线索转交管理员 {}", userid, adminId);
        } else {
            log.warn("企业微信成员离职：已冻结账号 {}，但未找到可接收客户的管理员", userid);
        }
        return true;
    }

    private Upsert upsert(WeComClient.WeComUser member) {
        String userid = member.userid();
        SysUser user = findByWecomUserid(userid);
        if (user == null && StringUtils.hasText(member.mobile())) {
            user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getPhone, member.mobile().trim()));
        }
        if (user != null) {
            if (UserRole.ADMIN.name().equals(user.getRole())) {
                return Upsert.SKIPPED;
            }
            boolean changed = false;
            if (!userid.equals(user.getWecomUserid())) {
                user.setWecomUserid(userid);
                changed = true;
            }
            if (StringUtils.hasText(member.name()) && !member.name().equals(user.getName())) {
                user.setName(member.name());
                changed = true;
            }
            if (StringUtils.hasText(member.mobile())) {
                String mobile = member.mobile().trim();
                if (!mobile.equals(user.getPhone()) && phoneAvailable(mobile, user.getId())) {
                    user.setPhone(mobile);
                    changed = true;
                }
            }
            if (!SOURCE_WECOM.equals(user.getSource())) {
                user.setSource(SOURCE_WECOM);
                changed = true;
            }
            if (changed) {
                user.setUpdatedAt(LocalDateTime.now());
                userMapper.updateById(user);
                return Upsert.UPDATED;
            }
            return Upsert.SKIPPED;
        }
        SysUser created = new SysUser();
        created.setWecomUserid(userid);
        created.setSource(SOURCE_WECOM);
        created.setPhone(resolvePhone(member));
        created.setPasswordHash(null);
        created.setName(StringUtils.hasText(member.name()) ? member.name() : "企微成员" + suffix(userid));
        created.setRole(UserRole.SALES.name());
        created.setStatus(UserStatus.ACTIVE.name());
        created.setIdVerified(false);
        created.setTokenVersion(0);
        userMapper.insert(created);
        log.info("企业微信成员自动建号：{} {}", userid, created.getName());
        return Upsert.CREATED;
    }

    private SysUser findByWecomUserid(String userid) {
        return userMapper.selectOne(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getWecomUserid, userid));
    }

    private boolean phoneAvailable(String phone, Long excludeId) {
        var wrapper = Wrappers.<SysUser>lambdaQuery().eq(SysUser::getPhone, phone);
        if (excludeId != null) {
            wrapper.ne(SysUser::getId, excludeId);
        }
        return userMapper.selectCount(wrapper) == 0;
    }

    private String resolvePhone(WeComClient.WeComUser member) {
        if (StringUtils.hasText(member.mobile())) {
            return member.mobile().trim();
        }
        String base = "wx_" + member.userid().replaceAll("[^A-Za-z0-9_]", "_");
        if (base.length() > 32) {
            base = base.substring(0, 32);
        }
        if (phoneAvailable(base, null)) {
            return base;
        }
        return "wx_" + UUID.randomUUID().toString().replace("-", "");
    }

    private CrmProperties.Wecom requireCallbackConfig() {
        CrmProperties.Wecom wecom = properties.getWecom();
        if (!wecom.isEnabled()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "企业微信集成未启用");
        }
        if (!StringUtils.hasText(wecom.getCallbackToken()) || !StringUtils.hasText(wecom.getCallbackAesKey())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "企业微信回调参数未配置");
        }
        return wecom;
    }

    private static String tag(String xml, String name) {
        if (xml == null) {
            return null;
        }
        Matcher cdata = Pattern.compile("<" + name + "><!\\[CDATA\\[(.*?)\\]\\]></" + name + ">",
                Pattern.DOTALL).matcher(xml);
        if (cdata.find()) {
            return cdata.group(1).trim();
        }
        Matcher plain = Pattern.compile("<" + name + ">(.*?)</" + name + ">", Pattern.DOTALL).matcher(xml);
        return plain.find() ? plain.group(1).trim() : null;
    }

    private static String suffix(String userid) {
        return userid.length() <= 6 ? userid : userid.substring(userid.length() - 4);
    }

    private static String trimSlash(String value) {
        return value != null && value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
