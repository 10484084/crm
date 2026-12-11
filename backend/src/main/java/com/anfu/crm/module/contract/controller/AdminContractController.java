package com.anfu.crm.module.contract.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.module.contract.dto.ContractDtos.ContractView;
import com.anfu.crm.module.contract.service.ContractService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/contracts")
@RequiredArgsConstructor
public class AdminContractController {
    private final ContractService contractService;

    @GetMapping("/{id}")
    public ApiResponse<ContractView> detail(@PathVariable Long id) {
        return ApiResponse.ok(contractService.adminDetail(id));
    }
}
