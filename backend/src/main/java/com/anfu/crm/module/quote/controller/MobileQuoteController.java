package com.anfu.crm.module.quote.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.module.log.annotation.OpLog;
import com.anfu.crm.module.quote.dto.QuoteDtos.Amounts;
import com.anfu.crm.module.quote.dto.QuoteDtos.QuoteView;
import com.anfu.crm.module.quote.dto.QuoteDtos.SaveQuoteRequest;
import com.anfu.crm.module.quote.service.QuoteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mobile/quotes")
@RequiredArgsConstructor
public class MobileQuoteController {
    private final QuoteService quoteService;

    @GetMapping
    public ApiResponse<PageResult<QuoteView>> list(@RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) Long customerId,
                                                    @RequestParam(defaultValue = "1") long page,
                                                    @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(quoteService.list(keyword, customerId, page, size));
    }

    @PostMapping("/preview")
    public ApiResponse<Amounts> preview(@Valid @RequestBody SaveQuoteRequest request) {
        return ApiResponse.ok(quoteService.preview(request));
    }

    @PostMapping
    @OpLog(type = "QUOTE", target = "报价单", detail = "新建报价")
    public ApiResponse<QuoteView> create(@Valid @RequestBody SaveQuoteRequest request) {
        return ApiResponse.ok(quoteService.create(request));
    }

    @PutMapping("/{id}")
    @OpLog(type = "QUOTE", target = "报价单", detail = "修改报价并覆盖原单")
    public ApiResponse<QuoteView> update(@PathVariable Long id, @Valid @RequestBody SaveQuoteRequest request) {
        return ApiResponse.ok(quoteService.update(id, request));
    }

    @GetMapping("/latest")
    public ApiResponse<QuoteView> latest(@RequestParam Long customerId) {
        return ApiResponse.ok(quoteService.latestByCustomer(customerId));
    }

    @GetMapping("/{id}")
    public ApiResponse<QuoteView> detail(@PathVariable Long id) {
        return ApiResponse.ok(quoteService.detail(id));
    }
}
