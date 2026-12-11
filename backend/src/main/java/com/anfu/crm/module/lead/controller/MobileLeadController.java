package com.anfu.crm.module.lead.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.module.lead.dto.LeadDtos.LeadView;
import com.anfu.crm.module.lead.service.LeadService;
import com.anfu.crm.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mobile/leads")
@RequiredArgsConstructor
public class MobileLeadController {

    private final LeadService leadService;

    @GetMapping
    public ApiResponse<PageResult<LeadView>> list(@RequestParam(required = false) String keyword,
                                                   @RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(defaultValue = "50") long size) {
        return ApiResponse.ok(leadService.list(keyword, null, page, size));
    }

    @PostMapping("/{id}/claim")
    public ApiResponse<Long> claim(@PathVariable Long id) {
        return ApiResponse.ok(leadService.claim(id, SecurityUtils.current().id()));
    }
}
