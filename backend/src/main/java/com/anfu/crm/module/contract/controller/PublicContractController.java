package com.anfu.crm.module.contract.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.module.contract.dto.ContractDtos.PublicContractView;
import com.anfu.crm.module.contract.dto.ContractDtos.PublicSignRequest;
import com.anfu.crm.module.contract.dto.ContractDtos.SignResult;
import com.anfu.crm.module.contract.service.ContractService;
import com.anfu.crm.security.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/public/contracts")
@RequiredArgsConstructor
public class PublicContractController {
    private final ContractService contractService;
    private final RateLimitService rateLimitService;

    @GetMapping("/sign")
    public ApiResponse<PublicContractView> detail(@RequestParam("sign") String contractNo,
                                                   @RequestParam String code,
                                                   HttpServletRequest httpRequest) {
        consumeRateLimit(contractNo, clientIp(httpRequest));
        return ApiResponse.ok(contractService.publicDetail(contractNo, code));
    }

    @PostMapping("/sign")
    public ApiResponse<SignResult> sign(@Valid @RequestBody PublicSignRequest request, HttpServletRequest httpRequest) {
        String ip = clientIp(httpRequest);
        consumeRateLimit(request.contractNo(), ip);
        return ApiResponse.ok(contractService.clientSign(request.contractNo(), request.code(), request.signatureData(),
                ip, httpRequest.getHeader("User-Agent")));
    }

    private void consumeRateLimit(String contractNo, String ip) {
        rateLimitService.consume("crm:rate:public-sign:" + ip + ":" + contractNo,
                10, Duration.ofMinutes(1), "签署链接访问过于频繁，请1分钟后再试");
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return StringUtils.hasText(forwarded) ? forwarded.split(",")[0].trim() : request.getRemoteAddr();
    }
}
