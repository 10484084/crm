package com.anfu.crm.module.customer.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.module.customer.dto.CustomerDtos.CustomerDetail;
import com.anfu.crm.module.customer.dto.CustomerDtos.CustomerListResult;
import com.anfu.crm.module.customer.dto.CustomerDtos.ReassignRequest;
import com.anfu.crm.module.customer.service.CustomerService;
import com.anfu.crm.module.log.annotation.OpLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/customers")
@RequiredArgsConstructor
public class AdminCustomerController {

    private final CustomerService customerService;

    @GetMapping
    public ApiResponse<CustomerListResult> list(@RequestParam(required = false) String status,
                                                 @RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) Long ownerId,
                                                 @RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(customerService.adminList(status, keyword, ownerId, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<CustomerDetail> detail(@PathVariable Long id) {
        return ApiResponse.ok(customerService.adminDetail(id));
    }

    @PostMapping("/{id}/reassign")
    @OpLog(type = "CUSTOMER", target = "全局客户", detail = "客户重新分配")
    public ApiResponse<Void> reassign(@PathVariable Long id, @Valid @RequestBody ReassignRequest request) {
        customerService.reassign(id, request.ownerId());
        return ApiResponse.ok();
    }
}
