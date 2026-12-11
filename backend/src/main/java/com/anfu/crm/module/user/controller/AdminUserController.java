package com.anfu.crm.module.user.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.module.log.annotation.OpLog;
import com.anfu.crm.module.user.dto.CreateAdminRequest;
import com.anfu.crm.module.user.dto.UpdateUserRequest;
import com.anfu.crm.module.user.dto.UserStats;
import com.anfu.crm.module.user.dto.UserView;
import com.anfu.crm.module.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserService userService;

    @GetMapping
    public ApiResponse<PageResult<UserView>> page(@RequestParam(required = false) String tab,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(userService.page(tab, keyword, page, size));
    }

    @GetMapping("/stats")
    public ApiResponse<UserStats> stats() {
        return ApiResponse.ok(userService.stats());
    }

    @GetMapping("/options")
    public ApiResponse<java.util.List<UserView>> salesOptions() {
        return ApiResponse.ok(userService.activeSalesOptions());
    }

    @PostMapping("/{id}/approve")
    @OpLog(type = "ACCOUNT", target = "账号审核", detail = "通过注册审核")
    public ApiResponse<Void> approve(@PathVariable Long id) {
        userService.approve(id);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/reject")
    @OpLog(type = "ACCOUNT", target = "账号审核", detail = "拒绝注册申请")
    public ApiResponse<Void> reject(@PathVariable Long id) {
        userService.reject(id);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/freeze")
    @OpLog(type = "ACCOUNT", target = "账号管理", detail = "冻结账号")
    public ApiResponse<Void> freeze(@PathVariable Long id) {
        userService.freeze(id);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/unfreeze")
    @OpLog(type = "ACCOUNT", target = "账号管理", detail = "解冻账号")
    public ApiResponse<Void> unfreeze(@PathVariable Long id) {
        userService.unfreeze(id);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @OpLog(type = "ACCOUNT", target = "账号管理", detail = "删除账号")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/admins")
    @OpLog(type = "ACCOUNT", target = "账号管理", detail = "新增管理员")
    public ApiResponse<UserView> createAdmin(@Valid @RequestBody CreateAdminRequest request) {
        return ApiResponse.ok(userService.createAdmin(request));
    }

    @PutMapping("/{id}")
    @OpLog(type = "ACCOUNT", target = "账号管理", detail = "编辑账号资料")
    public ApiResponse<UserView> update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request) {
        return ApiResponse.ok(userService.update(id, request));
    }
}
