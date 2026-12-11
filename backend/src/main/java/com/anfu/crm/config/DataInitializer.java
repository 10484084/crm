package com.anfu.crm.config;

import com.anfu.crm.common.enums.UserRole;
import com.anfu.crm.common.enums.UserStatus;
import com.anfu.crm.module.user.entity.SysUser;
import com.anfu.crm.module.user.mapper.SysUserMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 初始化管理员与演示业务员。生产环境通过 CRM_SEED_ENABLED 显式开启一次后关闭。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "crm.seed.enabled", havingValue = "true")
public class DataInitializer implements ApplicationRunner {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final CrmProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        CrmProperties.Seed seed = properties.getSeed();
        createIfAbsent(seed.getAdminPhone(), seed.getAdminPassword(), "系统管理员", UserRole.ADMIN);
        if (StringUtils.hasText(seed.getSalesPhone())) {
            createIfAbsent(seed.getSalesPhone(), seed.getSalesPassword(), "演示业务员", UserRole.SALES);
        }
    }

    private void createIfAbsent(String phone, String password, String name, UserRole role) {
        if (!StringUtils.hasText(phone) || !StringUtils.hasText(password)) {
            return;
        }
        long exists = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getPhone, phone));
        if (exists > 0) {
            return;
        }
        SysUser user = new SysUser();
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setName(name);
        user.setRole(role.name());
        user.setStatus(UserStatus.ACTIVE.name());
        user.setIdVerified(role == UserRole.ADMIN);
        user.setTokenVersion(0);
        userMapper.insert(user);
        log.info("已初始化{}账号: {}", role == UserRole.ADMIN ? "管理员" : "业务员", phone);
    }
}
