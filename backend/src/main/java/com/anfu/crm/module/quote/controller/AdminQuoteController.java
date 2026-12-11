package com.anfu.crm.module.quote.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.module.quote.dto.QuoteDtos.QuoteView;
import com.anfu.crm.module.quote.service.QuoteService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/quotes")
@RequiredArgsConstructor
public class AdminQuoteController {
    private final QuoteService quoteService;

    @GetMapping("/{id}")
    public ApiResponse<QuoteView> detail(@PathVariable Long id) {
        return ApiResponse.ok(quoteService.adminDetail(id));
    }
}
