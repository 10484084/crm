package com.anfu.crm.module.settings.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.module.log.annotation.OpLog;
import com.anfu.crm.module.settings.dto.SettingsDtos.CompanySettings;
import com.anfu.crm.module.settings.dto.SettingsDtos.PushResult;
import com.anfu.crm.module.settings.dto.SettingsDtos.PushSettings;
import com.anfu.crm.module.settings.dto.SettingsDtos.SavePushRequest;
import com.anfu.crm.module.settings.dto.SettingsDtos.SettingsView;
import com.anfu.crm.module.settings.service.SystemSettingService;
import com.anfu.crm.module.settings.service.TodoPushService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class SystemSettingController {

    private final SystemSettingService settingService;
    private final TodoPushService todoPushService;

    @GetMapping("/api/admin/settings")
    public ApiResponse<SettingsView> settings() {
        return ApiResponse.ok(new SettingsView(settingService.company(), settingService.push()));
    }

    @PutMapping("/api/admin/settings/company")
    @OpLog(type = "SYSTEM", target = "系统设置", detail = "修改公司信息")
    public ApiResponse<CompanySettings> saveCompany(@Valid @RequestBody CompanySettings request) {
        return ApiResponse.ok(settingService.saveCompany(request));
    }

    @PutMapping("/api/admin/settings/push")
    @OpLog(type = "SYSTEM", target = "系统设置", detail = "修改待办推送配置")
    public ApiResponse<PushSettings> savePush(@RequestBody SavePushRequest request) {
        return ApiResponse.ok(settingService.savePush(request));
    }

    @PostMapping("/api/admin/settings/push/test")
    @OpLog(type = "SYSTEM", target = "系统设置", detail = "测试待办推送")
    public ApiResponse<PushResult> testPush() {
        return ApiResponse.ok(todoPushService.testSend());
    }

    @GetMapping("/api/public/company")
    public ApiResponse<CompanySettings> publicCompany() {
        return ApiResponse.ok(settingService.company());
    }
}
