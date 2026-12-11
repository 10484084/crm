package com.anfu.crm.module.lead.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.module.lead.dto.LeadDtos.AssignRequest;
import com.anfu.crm.module.lead.dto.LeadDtos.BatchAssignRequest;
import com.anfu.crm.module.lead.dto.LeadDtos.LeadView;
import com.anfu.crm.module.lead.dto.LeadDtos.PreviewResponse;
import com.anfu.crm.module.lead.service.LeadImportService;
import com.anfu.crm.module.lead.service.LeadService;
import com.anfu.crm.module.log.annotation.OpLog;
import com.anfu.crm.security.SecurityUtils;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/admin/leads")
@RequiredArgsConstructor
public class AdminLeadController {

    private final LeadService leadService;
    private final LeadImportService leadImportService;

    @GetMapping
    public ApiResponse<PageResult<LeadView>> list(@RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) String district,
                                                   @RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(leadService.list(keyword, district, page, size));
    }

    @GetMapping("/districts")
    public ApiResponse<List<String>> districts() {
        return ApiResponse.ok(leadService.districts());
    }

    @PostMapping("/{id}/assign")
    @OpLog(type = "LEAD", target = "公海线索", detail = "单条分配线索")
    public ApiResponse<Void> assign(@PathVariable Long id, @Valid @RequestBody AssignRequest request) {
        leadService.assign(id, request.salesId(), SecurityUtils.current().id());
        return ApiResponse.ok();
    }

    @PostMapping("/batch-assign")
    @OpLog(type = "LEAD", target = "公海线索", detail = "批量分配线索")
    public ApiResponse<Integer> batchAssign(@Valid @RequestBody BatchAssignRequest request) {
        int count = leadService.batchAssign(request.ids(), request.salesId(), SecurityUtils.current().id());
        return ApiResponse.ok(count);
    }

    @PostMapping(value = "/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<PreviewResponse> preview(@RequestPart("file") MultipartFile file) {
        return ApiResponse.ok(leadImportService.preview(file, SecurityUtils.current().id()));
    }

    @PostMapping("/import/{batchId}/confirm")
    @OpLog(type = "LEAD", target = "公海线索", detail = "确认导入线索")
    public ApiResponse<Integer> confirm(@PathVariable Long batchId) {
        return ApiResponse.ok(leadImportService.confirm(batchId));
    }

    @GetMapping("/import/template")
    public void template(HttpServletResponse response) throws IOException {
        leadImportService.writeTemplate(response);
    }
}
