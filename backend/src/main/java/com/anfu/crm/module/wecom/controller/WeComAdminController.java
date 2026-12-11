package com.anfu.crm.module.wecom.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.module.log.annotation.OpLog;
import com.anfu.crm.module.wecom.service.WeComService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/wecom")
@RequiredArgsConstructor
public class WeComAdminController {

    private final WeComService weComService;

    @GetMapping("/status")
    public ApiResponse<WeComService.Status> status() {
        return ApiResponse.ok(weComService.status());
    }

    @PostMapping("/sync")
    @OpLog(type = "ACCOUNT", target = "企业微信", detail = "同步通讯录")
    public ApiResponse<WeComService.SyncResult> sync() {
        return ApiResponse.ok(weComService.syncAll());
    }

    @PostMapping("/test-message")
    @OpLog(type = "ACCOUNT", target = "企业微信", detail = "个人消息测试")
    public ApiResponse<String> testMessage(@RequestParam String userid) {
        return ApiResponse.ok(weComService.sendTestMessage(userid));
    }
}
