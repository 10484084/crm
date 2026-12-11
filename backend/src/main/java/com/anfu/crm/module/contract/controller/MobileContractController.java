package com.anfu.crm.module.contract.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.module.contract.dto.ContractDtos.ContractView;
import com.anfu.crm.module.contract.dto.ContractDtos.CreateRequest;
import com.anfu.crm.module.contract.dto.ContractDtos.SignLinkResponse;
import com.anfu.crm.module.contract.dto.ContractDtos.SignResult;
import com.anfu.crm.module.contract.dto.ContractDtos.SignatureRequest;
import com.anfu.crm.module.contract.dto.ContractDtos.VoidRequest;
import com.anfu.crm.module.contract.service.ContractService;
import com.anfu.crm.module.log.annotation.OpLog;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mobile/contracts")
@RequiredArgsConstructor
public class MobileContractController {
    private final ContractService contractService;

    @GetMapping
    public ApiResponse<PageResult<ContractView>> list(@RequestParam(required = false) String keyword,
                                                       @RequestParam(required = false) String status,
                                                       @RequestParam(required = false) Long customerId,
                                                       @RequestParam(defaultValue = "1") long page,
                                                       @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(contractService.list(keyword, status, customerId, page, size));
    }

    @PostMapping
    @OpLog(type = "CONTRACT", target = "合同管理", detail = "生成合同")
    public ApiResponse<ContractView> create(@Valid @RequestBody CreateRequest request) {
        return ApiResponse.ok(contractService.create(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<ContractView> detail(@PathVariable Long id) {
        return ApiResponse.ok(contractService.detail(id));
    }

    @PostMapping("/{id}/sign-link")
    public ApiResponse<SignLinkResponse> signLink(@PathVariable Long id) {
        return ApiResponse.ok(contractService.createSignLink(id));
    }

    @PostMapping("/{id}/sales-sign")
    @OpLog(type = "CONTRACT", target = "合同管理", detail = "业务员签署，合同生效")
    public ApiResponse<SignResult> salesSign(@PathVariable Long id, @Valid @RequestBody SignatureRequest request,
                                              HttpServletRequest httpRequest) {
        return ApiResponse.ok(contractService.salesSign(id, request.signatureData(), clientIp(httpRequest),
                httpRequest.getHeader("User-Agent")));
    }

    @PostMapping("/{id}/void")
    @OpLog(type = "CONTRACT", target = "合同管理", detail = "作废合同")
    public ApiResponse<Void> voidContract(@PathVariable Long id, @Valid @RequestBody VoidRequest request) {
        contractService.voidContract(id, request);
        return ApiResponse.ok();
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return StringUtils.hasText(forwarded) ? forwarded.split(",")[0].trim() : request.getRemoteAddr();
    }
}
