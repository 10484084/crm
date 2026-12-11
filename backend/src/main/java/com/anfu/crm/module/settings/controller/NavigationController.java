package com.anfu.crm.module.settings.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.module.log.annotation.OpLog;
import com.anfu.crm.module.settings.dto.NavigationDtos.GroupView;
import com.anfu.crm.module.settings.dto.NavigationDtos.LinkView;
import com.anfu.crm.module.settings.dto.NavigationDtos.SaveGroupRequest;
import com.anfu.crm.module.settings.dto.NavigationDtos.SaveLinkRequest;
import com.anfu.crm.module.settings.service.NavigationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class NavigationController {

    private final NavigationService navigationService;

    @GetMapping("/api/admin/navigation")
    public ApiResponse<List<GroupView>> adminList() {
        return ApiResponse.ok(navigationService.list(false));
    }

    @GetMapping("/api/public/navigation")
    public ApiResponse<List<GroupView>> publicList() {
        return ApiResponse.ok(navigationService.list(true));
    }

    @PostMapping("/api/admin/navigation/groups")
    @OpLog(type = "SYSTEM", target = "网址导航", detail = "新增导航分组")
    public ApiResponse<GroupView> createGroup(@Valid @RequestBody SaveGroupRequest request) {
        return ApiResponse.ok(navigationService.createGroup(request));
    }

    @PutMapping("/api/admin/navigation/groups/{id}")
    @OpLog(type = "SYSTEM", target = "网址导航", detail = "修改导航分组")
    public ApiResponse<Void> updateGroup(@PathVariable Long id, @Valid @RequestBody SaveGroupRequest request) {
        navigationService.updateGroup(id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/api/admin/navigation/groups/{id}")
    @OpLog(type = "SYSTEM", target = "网址导航", detail = "删除导航分组")
    public ApiResponse<Void> deleteGroup(@PathVariable Long id) {
        navigationService.deleteGroup(id);
        return ApiResponse.ok();
    }

    @PostMapping("/api/admin/navigation/links")
    @OpLog(type = "SYSTEM", target = "网址导航", detail = "新增导航链接")
    public ApiResponse<LinkView> createLink(@Valid @RequestBody SaveLinkRequest request) {
        return ApiResponse.ok(navigationService.createLink(request));
    }

    @PutMapping("/api/admin/navigation/links/{id}")
    @OpLog(type = "SYSTEM", target = "网址导航", detail = "修改导航链接")
    public ApiResponse<Void> updateLink(@PathVariable Long id, @Valid @RequestBody SaveLinkRequest request) {
        navigationService.updateLink(id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/api/admin/navigation/links/{id}")
    @OpLog(type = "SYSTEM", target = "网址导航", detail = "删除导航链接")
    public ApiResponse<Void> deleteLink(@PathVariable Long id) {
        navigationService.deleteLink(id);
        return ApiResponse.ok();
    }
}
