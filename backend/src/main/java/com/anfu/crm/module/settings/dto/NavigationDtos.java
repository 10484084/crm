package com.anfu.crm.module.settings.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public final class NavigationDtos {

    public record GroupView(Long id, String name, int sort, List<LinkView> links) {
    }

    public record LinkView(Long id, Long groupId, String name, String url, int sort, boolean enabled) {
    }

    public record SaveGroupRequest(@NotBlank(message = "分组名称不能为空") String name, int sort) {
    }

    public record SaveLinkRequest(@NotNull(message = "请选择所属分组") Long groupId,
                                  @NotBlank(message = "链接名称不能为空") String name,
                                  @NotBlank(message = "URL 不能为空") String url,
                                  int sort, boolean enabled) {
    }
}
