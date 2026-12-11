package com.anfu.crm.module.product.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.module.product.dto.ProductDtos.GroupView;
import com.anfu.crm.module.product.dto.ProductDtos.ProductView;
import com.anfu.crm.module.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/mobile/products")
@RequiredArgsConstructor
public class MobileProductController {

    private final ProductService productService;

    @GetMapping("/groups")
    public ApiResponse<List<GroupView>> groups() {
        return ApiResponse.ok(productService.groups(true));
    }

    @GetMapping
    public ApiResponse<PageResult<ProductView>> products(@RequestParam(required = false) Long groupId,
                                                          @RequestParam(required = false) String keyword,
                                                          @RequestParam(defaultValue = "1") long page,
                                                          @RequestParam(defaultValue = "100") long size) {
        return ApiResponse.ok(productService.products(groupId, keyword, null, page, size, true));
    }
}
