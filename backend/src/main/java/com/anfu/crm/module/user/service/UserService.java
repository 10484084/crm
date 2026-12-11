package com.anfu.crm.module.user.service;

import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.common.enums.UserRole;
import com.anfu.crm.common.enums.UserStatus;
import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.module.user.dto.CreateAdminRequest;
import com.anfu.crm.module.user.dto.UpdateUserRequest;
import com.anfu.crm.module.user.dto.UserStats;
import com.anfu.crm.module.user.dto.UserView;
import com.anfu.crm.module.user.entity.SysUser;
import com.anfu.crm.module.user.mapper.SysUserMapper;
import com.anfu.crm.security.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class UserService {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    public PageResult<UserView> page(String tab, String keyword, long page, long size) {
        LambdaQueryWrapper<SysUser> wrapper = tabWrapper(tab);
        if (StringUtils.hasText(keyword)) {
            String like = "%" + keyword.trim() + "%";
            wrapper.and(w -> w.like(SysUser::getPhone, like)
                    .or().like(SysUser::getName, like)
                    .or().like(SysUser::getRealName, like));
        }
        wrapper.orderByDesc(SysUser::getId);
        Page<SysUser> result = userMapper.selectPage(
                new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100)), wrapper);
        return new PageResult<>(result.getRecords().stream().map(this::toView).toList(),
                result.getTotal(), page, size);
    }

    public java.util.List<UserView> activeSalesOptions() {
        return userMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getRole, UserRole.SALES.name())
                        .eq(SysUser::getStatus, UserStatus.ACTIVE.name())
                        .orderByAsc(SysUser::getName))
                .stream()
                .filter(UserService::isEligibleSales)
                .map(this::toView).toList();
    }

    /**
     * 可分配的业务员：已实名，或预置/手工命名的业务员（排除自动生成的“业务员0001”）。
     */
    public static boolean isEligibleSales(SysUser user) {
        if (!UserStatus.ACTIVE.name().equals(user.getStatus())
                || !UserRole.SALES.name().equals(user.getRole())) {
            return false;
        }
        if (Boolean.TRUE.equals(user.getIdVerified())) {
            return true;
        }
        String name = user.getName() == null ? "" : user.getName();
        return !name.matches("^业务员\\d{4}$") && !name.equals(user.getPhone());
    }

    public UserStats stats() {        return new UserStats(
                count(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getStatus, UserStatus.PENDING.name())),
                count(Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getRole, UserRole.SALES.name())
                        .eq(SysUser::getStatus, UserStatus.ACTIVE.name())),
                count(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getStatus, UserStatus.FROZEN.name())),
                count(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getRole, UserRole.ADMIN.name()))
        );
    }

    @Transactional
    public void approve(Long id) {
        SysUser user = requireUser(id);
        if (!UserStatus.PENDING.name().equals(user.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "仅待审核账号可通过审核");
        }
        user.setStatus(UserStatus.ACTIVE.name());
        touch(user);
    }

    @Transactional
    public void reject(Long id) {
        SysUser user = requireUser(id);
        if (!UserStatus.PENDING.name().equals(user.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "仅待审核账号可被拒绝");
        }
        userMapper.deleteById(id);
    }

    @Transactional
    public void freeze(Long id) {
        SysUser user = requireUser(id);
        if (id.equals(SecurityUtils.current().id())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不能冻结当前登录账号");
        }
        if (!UserStatus.ACTIVE.name().equals(user.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "仅正常账号可被冻结");
        }
        if (UserRole.ADMIN.name().equals(user.getRole()) && activeAdminCount() <= 1) {
            throw new BizException(ErrorCode.LAST_ADMIN);
        }
        user.setStatus(UserStatus.FROZEN.name());
        user.setTokenVersion(currentVersion(user) + 1);
        touch(user);
        if (UserRole.SALES.name().equals(user.getRole())) {
            transferBusinessData(id);
        }
    }

    public Long transferBusinessData(Long userId) {
        Long adminId = jdbcTemplate.query(
                "SELECT id FROM sys_user WHERE role = 'ADMIN' AND status = 'ACTIVE' ORDER BY id LIMIT 1",
                rs -> rs.next() ? rs.getLong(1) : null);
        if (adminId == null) {
            return null;
        }
        LocalDateTime now = LocalDateTime.now();
        jdbcTemplate.update("UPDATE customer SET owner_id = ?, updated_by = ?, updated_at = ? WHERE owner_id = ?",
                adminId, adminId, now, userId);
        jdbcTemplate.update("UPDATE lead SET claimed_by = ? WHERE claimed_by = ?", adminId, userId);
        return adminId;
    }

    @Transactional
    public void unfreeze(Long id) {
        SysUser user = requireUser(id);
        if (!UserStatus.FROZEN.name().equals(user.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "仅冻结账号可被解冻");
        }
        user.setStatus(UserStatus.ACTIVE.name());
        touch(user);
    }

    @Transactional
    public void delete(Long id) {
        SysUser user = requireUser(id);
        if (id.equals(SecurityUtils.current().id())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不能删除当前登录账号");
        }
        if (UserRole.ADMIN.name().equals(user.getRole())) {
            long activeAdmins = activeAdminCount();
            boolean activeAccount = UserStatus.ACTIVE.name().equals(user.getStatus());
            if (activeAdmins == 0 || (activeAccount && activeAdmins <= 1)) {
                throw new BizException(ErrorCode.LAST_ADMIN);
            }
        }
        if (businessDataCount(id) > 0) {
            throw new BizException(ErrorCode.ACCOUNT_HAS_DATA);
        }
        userMapper.deleteById(id);
    }

    @Transactional
    public UserView createAdmin(CreateAdminRequest request) {
        if (existsPhone(request.phone(), null)) {
            throw new BizException(ErrorCode.PHONE_REGISTERED);
        }
        SysUser user = new SysUser();
        user.setPhone(request.phone());
        user.setName(request.name().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(UserRole.ADMIN.name());
        user.setStatus(UserStatus.ACTIVE.name());
        user.setIdVerified(false);
        user.setTokenVersion(0);
        userMapper.insert(user);
        return toView(user);
    }

    @Transactional
    public UserView update(Long id, UpdateUserRequest request) {
        SysUser user = requireUser(id);
        if (existsPhone(request.phone(), id)) {
            throw new BizException(ErrorCode.PHONE_REGISTERED);
        }
        user.setName(request.name().trim());
        user.setPhone(request.phone());
        if (StringUtils.hasText(request.password())) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
            user.setTokenVersion(currentVersion(user) + 1);
        }
        if (request.wecomUserid() != null) {
            String wecomUserid = request.wecomUserid().trim();
            if (StringUtils.hasText(wecomUserid) && existsWecomUserid(wecomUserid, id)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "该企业微信 UserID 已绑定其他账号");
            }
            user.setWecomUserid(StringUtils.hasText(wecomUserid) ? wecomUserid : null);
        }
        touch(user);
        return toView(user);
    }

    private LambdaQueryWrapper<SysUser> tabWrapper(String tab) {
        LambdaQueryWrapper<SysUser> wrapper = Wrappers.lambdaQuery();
        String normalized = StringUtils.hasText(tab) ? tab : "pending";
        switch (normalized) {
            case "pending" -> wrapper.eq(SysUser::getStatus, UserStatus.PENDING.name());
            case "sales" -> wrapper
                    .eq(SysUser::getRole, UserRole.SALES.name())
                    .eq(SysUser::getStatus, UserStatus.ACTIVE.name());
            case "frozen" -> wrapper.eq(SysUser::getStatus, UserStatus.FROZEN.name());
            case "admins" -> wrapper.eq(SysUser::getRole, UserRole.ADMIN.name());
            default -> {
                // all：不附加条件
            }
        }
        return wrapper;
    }

    private long count(LambdaQueryWrapper<SysUser> wrapper) {
        return userMapper.selectCount(wrapper);
    }

    private long activeAdminCount() {
        return userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getRole, UserRole.ADMIN.name())
                .eq(SysUser::getStatus, UserStatus.ACTIVE.name()));
    }

    private long businessDataCount(Long userId) {
        Long count = jdbcTemplate.queryForObject("""
                SELECT (SELECT COUNT(*) FROM customer WHERE owner_id = ?)
                     + (SELECT COUNT(*) FROM quote WHERE owner_id = ?)
                     + (SELECT COUNT(*) FROM contract WHERE owner_id = ?)
                     + (SELECT COUNT(*) FROM todo WHERE owner_id = ?)
                """, Long.class, userId, userId, userId, userId);
        return count == null ? 0 : count;
    }

    private boolean existsPhone(String phone, Long excludeId) {
        LambdaQueryWrapper<SysUser> wrapper = Wrappers.<SysUser>lambdaQuery().eq(SysUser::getPhone, phone);
        if (excludeId != null) {
            wrapper.ne(SysUser::getId, excludeId);
        }
        return userMapper.selectCount(wrapper) > 0;
    }

    private boolean existsWecomUserid(String wecomUserid, Long excludeId) {
        LambdaQueryWrapper<SysUser> wrapper = Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getWecomUserid, wecomUserid);
        if (excludeId != null) {
            wrapper.ne(SysUser::getId, excludeId);
        }
        return userMapper.selectCount(wrapper) > 0;
    }

    private SysUser requireUser(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "账号不存在");
        }
        return user;
    }

    private int currentVersion(SysUser user) {
        return user.getTokenVersion() == null ? 0 : user.getTokenVersion();
    }

    private void touch(SysUser user) {
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    private UserView toView(SysUser user) {
        return new UserView(user.getId(), user.getPhone(), user.getName(), user.getRole(),
                user.getStatus(), user.getRealName(), user.getIdVerified(), user.getCreatedAt(),
                user.getSource(), user.getWecomUserid());
    }
}
