package com.anfu.crm.module.auth.service;

import com.anfu.crm.common.enums.UserRole;
import com.anfu.crm.common.enums.UserStatus;
import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.common.util.IdCardUtils;
import com.anfu.crm.config.CrmProperties;
import com.anfu.crm.module.auth.dto.AuthResult;
import com.anfu.crm.module.auth.dto.ChangePasswordRequest;
import com.anfu.crm.module.auth.dto.ChangePhoneRequest;
import com.anfu.crm.module.auth.dto.LoginRequest;
import com.anfu.crm.module.auth.dto.RealnameRequest;
import com.anfu.crm.module.auth.dto.RegisterRequest;
import com.anfu.crm.module.auth.dto.UserProfile;
import com.anfu.crm.module.user.entity.SysUser;
import com.anfu.crm.module.user.mapper.SysUserMapper;
import com.anfu.crm.security.AesCipher;
import com.anfu.crm.security.JwtService;
import com.anfu.crm.security.TokenStore;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenStore tokenStore;
    private final SmsCodeService smsCodeService;
    private final AesCipher aesCipher;
    private final CrmProperties properties;
    private final SecureRandom random = new SecureRandom();

    public AuthResult login(LoginRequest request, boolean adminOnly) {
        SysUser user = findByPhone(request.phone());
        if (user == null || user.getPasswordHash() == null
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.INVALID_CREDENTIALS);
        }
        ensureLoginAllowed(user, adminOnly);
        return issueTokens(user);
    }

    /**
     * 已通过企业微信确认身份的成员直接签发登录态，无需本地密码。
     */
    public AuthResult loginAs(SysUser user) {
        ensureLoginAllowed(user, false);
        return issueTokens(user);
    }

    @Transactional
    public AuthResult refresh(String refreshToken) {
        Long userId = tokenStore.find(refreshToken);
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null || !UserStatus.ACTIVE.name().equals(user.getStatus())) {
            tokenStore.remove(refreshToken);
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        tokenStore.remove(refreshToken);
        return issueTokens(user);
    }

    @Transactional
    public void logout(String refreshToken, Long fallbackUserId) {
        Long userId = tokenStore.find(refreshToken);
        if (userId == null) {
            userId = fallbackUserId;
        }
        tokenStore.remove(refreshToken);
        if (userId != null) {
            SysUser user = userMapper.selectById(userId);
            if (user != null) {
                bumpTokenVersion(user);
            }
        }
    }

    public UserProfile me(Long userId) {
        return toProfile(requireUser(userId));
    }

    @Transactional
    public void register(RegisterRequest request) {
        smsCodeService.verify(request.phone(), request.smsCode());
        if (findByPhone(request.phone()) != null) {
            throw new BizException(ErrorCode.PHONE_REGISTERED);
        }
        SysUser user = new SysUser();
        user.setPhone(request.phone());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setName("业务员" + request.phone().substring(7));
        user.setRole(UserRole.SALES.name());
        user.setStatus(UserStatus.PENDING.name());
        user.setIdVerified(false);
        user.setTokenVersion(0);
        userMapper.insert(user);
    }

    @Transactional
    public UserProfile realname(Long userId, RealnameRequest request) {
        if (!IdCardUtils.isValid(request.idCard())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请输入正确的 18 位身份证号");
        }
        SysUser user = requireUser(userId);
        user.setRealName(request.realName().trim());
        user.setName(request.realName().trim());
        user.setIdCardCipher(aesCipher.encrypt(request.idCard().toUpperCase()));
        user.setIdVerified(true);
        userMapper.updateById(user);
        return toProfile(user);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        SysUser user = requireUser(userId);
        if (!passwordEncoder.matches(request.oldPassword(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "原密码不正确");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        bumpTokenVersion(user);
    }

    @Transactional
    public void changePhone(Long userId, ChangePhoneRequest request) {
        SysUser user = requireUser(userId);
        smsCodeService.verify(request.newPhone(), request.smsCode());
        SysUser exists = findByPhone(request.newPhone());
        if (exists != null && !exists.getId().equals(userId)) {
            throw new BizException(ErrorCode.PHONE_REGISTERED);
        }
        user.setPhone(request.newPhone());
        userMapper.updateById(user);
    }

    public SysUser requireUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return user;
    }

    public UserProfile toProfile(SysUser user) {
        String idCardMasked = null;
        if (user.getIdVerified() != null && user.getIdVerified() && user.getIdCardCipher() != null) {
            try {
                idCardMasked = IdCardUtils.mask(aesCipher.decrypt(user.getIdCardCipher()));
            } catch (RuntimeException ignored) {
                idCardMasked = null;
            }
        }
        return new UserProfile(
                user.getId(),
                user.getPhone(),
                user.getName(),
                user.getRole(),
                user.getStatus(),
                user.getRealName(),
                Boolean.TRUE.equals(user.getIdVerified()),
                idCardMasked,
                user.getCreatedAt()
        );
    }

    private void ensureLoginAllowed(SysUser user, boolean adminOnly) {
        if (UserStatus.PENDING.name().equals(user.getStatus())) {
            throw new BizException(ErrorCode.ACCOUNT_PENDING);
        }
        if (UserStatus.FROZEN.name().equals(user.getStatus())) {
            throw new BizException(ErrorCode.ACCOUNT_FROZEN);
        }
        if (adminOnly && !UserRole.ADMIN.name().equals(user.getRole())) {
            throw new BizException(ErrorCode.ADMIN_REQUIRED, "仅管理员可登录管理后台");
        }
    }

    private AuthResult issueTokens(SysUser user) {
        String refreshToken = newRefreshToken();
        tokenStore.save(refreshToken, user.getId(), properties.getAuth().getRefreshTokenTtl());
        return new AuthResult(
                jwtService.generateAccessToken(user),
                refreshToken,
                jwtService.accessTokenTtlSeconds(),
                toProfile(user)
        );
    }

    private SysUser findByPhone(String phone) {
        return userMapper.selectOne(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getPhone, phone));
    }

    private void bumpTokenVersion(SysUser user) {
        int current = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
        user.setTokenVersion(current + 1);
        userMapper.updateById(user);
    }

    private String newRefreshToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
