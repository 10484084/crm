package com.anfu.crm.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 系统配置项，统一以 crm.* 为前缀。
 */
@Data
@ConfigurationProperties(prefix = "crm")
public class CrmProperties {

    private Auth auth = new Auth();
    private Sms sms = new Sms();
    private Security security = new Security();
    private Seed seed = new Seed();
    private Wecom wecom = new Wecom();

    @Data
    public static class Auth {
        private String jwtSecret;
        private Duration accessTokenTtl = Duration.ofMinutes(30);
        private Duration refreshTokenTtl = Duration.ofDays(7);
        private String cookieName = "crm_refresh";
        private boolean cookieSecure = false;
        private String cookieSameSite = "Lax";
        private String tokenStore = "memory";
    }

    @Data
    public static class Sms {
        private String fixedCode = "123456";
        private Duration ttl = Duration.ofMinutes(5);
        private Duration interval = Duration.ofSeconds(60);
    }

    @Data
    public static class Security {
        private String idCardKey;
    }

    @Data
    public static class Seed {
        private boolean enabled = false;
        private String adminPhone = "admin";
        private String adminPassword = "admin";
        private String salesPhone;
        private String salesPassword;
    }

    @Data
    public static class Wecom {
        private boolean enabled = false;
        private String corpId;
        private String agentId;
        /** 自建应用 Secret：OAuth 免登录、读取应用可见范围内成员 */
        private String secret;
        /** 通讯录同步 Secret：全量拉取通讯录 */
        private String contactSecret;
        /** 通讯录回调 Token */
        private String callbackToken;
        /** 通讯录回调 EncodingAESKey（43 位） */
        private String callbackAesKey;
        /** 同步的根部门 ID，默认 1（根部门），包含子部门 */
        private Long departmentId = 1L;
        /** 移动端访问地址，用于 OAuth 回跳 */
        private String publicBaseUrl = "https://crm.76779.cn";
    }
}
