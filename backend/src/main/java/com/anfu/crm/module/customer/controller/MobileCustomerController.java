package com.anfu.crm.module.customer.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.module.customer.dto.CustomerDtos.AbandonRequest;
import com.anfu.crm.module.customer.dto.CustomerDtos.CreateCustomerRequest;
import com.anfu.crm.module.customer.dto.CustomerDtos.CustomerDetail;
import com.anfu.crm.module.customer.dto.CustomerDtos.CustomerListResult;
import com.anfu.crm.module.customer.dto.CustomerDtos.CustomerView;
import com.anfu.crm.module.customer.dto.CustomerDtos.FollowRequest;
import com.anfu.crm.module.customer.dto.CustomerDtos.FollowView;
import com.anfu.crm.module.customer.service.CustomerService;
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
@RequestMapping("/api/mobile/customers")
@RequiredArgsConstructor
public class MobileCustomerController {

    private final CustomerService customerService;

    @GetMapping
    public ApiResponse<CustomerListResult> list(@RequestParam(required = false) String status,
                                                 @RequestParam(required = false) String keyword,
                                                 @RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(customerService.list(status, keyword, page, size));
    }

    @PostMapping
    public ApiResponse<CustomerView> create(@Valid @RequestBody CreateCustomerRequest request) {
        return ApiResponse.ok(customerService.create(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<CustomerDetail> detail(@PathVariable Long id) {
        return ApiResponse.ok(customerService.detail(id));
    }

    @PostMapping("/{id}/follows")
    public ApiResponse<FollowView> follow(@PathVariable Long id, @Valid @RequestBody FollowRequest request) {
        return ApiResponse.ok(customerService.addFollow(id, request));
    }

    @PostMapping("/{id}/abandon")
    public ApiResponse<Void> abandon(@PathVariable Long id, @Valid @RequestBody AbandonRequest request) {
        customerService.abandon(id, request);
        return ApiResponse.ok();
    }
}
