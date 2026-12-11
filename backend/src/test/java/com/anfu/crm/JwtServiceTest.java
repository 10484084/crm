package com.anfu.crm;

import com.anfu.crm.config.CrmProperties;
import com.anfu.crm.module.user.entity.SysUser;
import com.anfu.crm.security.JwtService;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    @Test
    void generatesAndParsesAccessToken() {
        CrmProperties properties = new CrmProperties();
        properties.getAuth().setJwtSecret("test-secret-for-jwt-service-must-be-long-enough");
        properties.getAuth().setAccessTokenTtl(Duration.ofMinutes(10));
        JwtService jwtService = new JwtService(properties);

        SysUser user = new SysUser();
        user.setId(9L);
        user.setPhone("18600000000");
        user.setName("张三");
        user.setRole("SALES");
        user.setTokenVersion(3);

        String token = jwtService.generateAccessToken(user);
        Claims claims = jwtService.parse(token);

        assertThat(claims.getSubject()).isEqualTo("9");
        assertThat(claims.get("role", String.class)).isEqualTo("SALES");
        assertThat(claims.get("tv", Integer.class)).isEqualTo(3);
        assertThat(jwtService.accessTokenTtlSeconds()).isEqualTo(600);
    }
}
