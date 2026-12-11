package com.anfu.crm.module.log.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.module.log.annotation.OpLog;
import com.anfu.crm.module.log.entity.OperationLog;
import com.anfu.crm.module.log.service.OperationLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/logs")
@RequiredArgsConstructor
public class AdminLogController {

    private final OperationLogService operationLogService;

    @GetMapping
    public ApiResponse<PageResult<OperationLog>> page(@RequestParam(required = false) String type,
                                                      @RequestParam(defaultValue = "1") long page,
                                                      @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(operationLogService.page(type, page, size));
    }

    @DeleteMapping
    @OpLog(type = "SYSTEM", target = "操作日志", detail = "清空操作日志（归档隐藏）")
    public ApiResponse<Void> clear() {
        operationLogService.archiveAll();
        return ApiResponse.ok();
    }
}
