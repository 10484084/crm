package com.anfu.crm.module.settings.service;

import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.module.settings.dto.NavigationDtos.GroupView;
import com.anfu.crm.module.settings.dto.NavigationDtos.LinkView;
import com.anfu.crm.module.settings.dto.NavigationDtos.SaveGroupRequest;
import com.anfu.crm.module.settings.dto.NavigationDtos.SaveLinkRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NavigationService {

    private final JdbcTemplate jdbcTemplate;

    public List<GroupView> list(boolean publicOnly) {
        List<GroupBase> groups = jdbcTemplate.query("SELECT id, name, sort FROM nav_group ORDER BY sort, id",
                (rs, rowNum) -> new GroupBase(rs.getLong("id"), rs.getString("name"), rs.getInt("sort")));
        return groups.stream().map(group -> new GroupView(group.id(), group.name(), group.sort(), jdbcTemplate.query(
                "SELECT id, group_id, name, url, sort, enabled FROM nav_link WHERE group_id = ?"
                        + (publicOnly ? " AND enabled = 1" : "") + " ORDER BY sort, id",
                (rs, rowNum) -> new LinkView(rs.getLong("id"), rs.getLong("group_id"), rs.getString("name"),
                        rs.getString("url"), rs.getInt("sort"), rs.getBoolean("enabled")), group.id()))).toList();
    }

    @Transactional
    public GroupView createGroup(SaveGroupRequest request) {
        String name = validateGroup(request);
        Integer duplicate = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM nav_group WHERE name = ?", Integer.class, name);
        if (duplicate != null && duplicate > 0) {
            throw new BizException(ErrorCode.CONFLICT, "分组名称不能重复");
        }
        KeyHolder keys = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            var statement = connection.prepareStatement("INSERT INTO nav_group(name, sort, created_at, updated_at) VALUES (?, ?, ?, ?)",
                    new String[]{"id"});
            statement.setString(1, name);
            statement.setInt(2, request.sort());
            statement.setObject(3, LocalDateTime.now());
            statement.setObject(4, LocalDateTime.now());
            return statement;
        }, keys);
        Long id = keys.getKey().longValue();
        return new GroupView(id, name, request.sort(), List.of());
    }

    @Transactional
    public void updateGroup(Long id, SaveGroupRequest request) {
        requireGroup(id);
        String name = validateGroup(request);
        Long duplicate = jdbcTemplate.query("SELECT id FROM nav_group WHERE name = ? AND id <> ?",
                rs -> rs.next() ? rs.getLong(1) : null, name, id);
        if (duplicate != null) {
            throw new BizException(ErrorCode.CONFLICT, "分组名称不能重复");
        }
        jdbcTemplate.update("UPDATE nav_group SET name = ?, sort = ?, updated_at = ? WHERE id = ?",
                name, request.sort(), LocalDateTime.now(), id);
    }

    @Transactional
    public void deleteGroup(Long id) {
        requireGroup(id);
        Integer links = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM nav_link WHERE group_id = ?", Integer.class, id);
        if (links != null && links > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请先移走或删除分组内链接");
        }
        jdbcTemplate.update("DELETE FROM nav_group WHERE id = ?", id);
    }

    @Transactional
    public LinkView createLink(SaveLinkRequest request) {
        requireGroup(request.groupId());
        validateLink(request);
        KeyHolder keys = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            var statement = connection.prepareStatement("INSERT INTO nav_link(group_id, name, url, sort, enabled, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    new String[]{"id"});
            statement.setLong(1, request.groupId());
            statement.setString(2, request.name().trim());
            statement.setString(3, request.url().trim());
            statement.setInt(4, request.sort());
            statement.setBoolean(5, request.enabled());
            statement.setObject(6, LocalDateTime.now());
            statement.setObject(7, LocalDateTime.now());
            return statement;
        }, keys);
        return new LinkView(keys.getKey().longValue(), request.groupId(), request.name().trim(), request.url().trim(),
                request.sort(), request.enabled());
    }

    @Transactional
    public void updateLink(Long id, SaveLinkRequest request) {
        requireGroup(request.groupId());
        validateLink(request);
        int updated = jdbcTemplate.update("UPDATE nav_link SET group_id = ?, name = ?, url = ?, sort = ?, enabled = ?, updated_at = ? WHERE id = ?",
                request.groupId(), request.name().trim(), request.url().trim(), request.sort(), request.enabled(),
                LocalDateTime.now(), id);
        if (updated == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "链接不存在");
        }
    }

    @Transactional
    public void deleteLink(Long id) {
        if (jdbcTemplate.update("DELETE FROM nav_link WHERE id = ?", id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "链接不存在");
        }
    }

    private String validateGroup(SaveGroupRequest request) {
        if (!StringUtils.hasText(request.name())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "分组名称不能为空");
        }
        return request.name().trim();
    }

    private void validateLink(SaveLinkRequest request) {
        if (!StringUtils.hasText(request.name()) || !StringUtils.hasText(request.url())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "链接名称和 URL 不能为空");
        }
        if (!request.url().trim().matches("^https?://.+")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "URL 必须以 http:// 或 https:// 开头");
        }
    }

    private void requireGroup(Long id) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM nav_group WHERE id = ?", Integer.class, id);
        if (count == null || count == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "导航分组不存在");
        }
    }

    private record GroupBase(Long id, String name, int sort) {
    }
}
