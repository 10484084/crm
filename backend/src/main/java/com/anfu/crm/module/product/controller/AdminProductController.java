package com.anfu.crm.module.product.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.module.log.annotation.OpLog;
import com.anfu.crm.module.product.dto.ProductDtos.GroupView;
import com.anfu.crm.module.product.dto.ProductDtos.PriceRequest;
import com.anfu.crm.module.product.dto.ProductDtos.ProductView;
import com.anfu.crm.module.product.dto.ProductDtos.SaveGroupRequest;
import com.anfu.crm.module.product.dto.ProductDtos.SaveProductRequest;
import com.anfu.crm.module.product.dto.ProductDtos.SortRequest;
import com.anfu.crm.module.product.dto.ProductDtos.StatusRequest;
import com.anfu.crm.module.product.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminProductController {

    private final ProductService productService;

    @GetMapping("/product-groups")
    public ApiResponse<List<GroupView>> groups() {
        return ApiResponse.ok(productService.groups(false));
    }

    @PostMapping("/product-groups")
    @OpLog(type = "PRODUCT", target = "商品分组", detail = "新增商品分组")
    public ApiResponse<GroupView> createGroup(@Valid @RequestBody SaveGroupRequest request) {
        return ApiResponse.ok(productService.createGroup(request));
    }

    @PutMapping("/product-groups/{id}")
    @OpLog(type = "PRODUCT", target = "商品分组", detail = "修改商品分组")
    public ApiResponse<GroupView> updateGroup(@PathVariable Long id, @Valid @RequestBody SaveGroupRequest request) {
        return ApiResponse.ok(productService.updateGroup(id, request));
    }

    @DeleteMapping("/product-groups/{id}")
    @OpLog(type = "PRODUCT", target = "商品分组", detail = "删除商品分组")
    public ApiResponse<Void> deleteGroup(@PathVariable Long id) {
        productService.deleteGroup(id);
        return ApiResponse.ok();
    }

    @PutMapping("/product-groups/sort")
    @OpLog(type = "PRODUCT", target = "商品分组", detail = "调整分组排序")
    public ApiResponse<Void> sortGroups(@Valid @RequestBody SortRequest request) {
        productService.sortGroups(request.ids());
        return ApiResponse.ok();
    }

    @GetMapping("/products")
    public ApiResponse<PageResult<ProductView>> products(@RequestParam(required = false) Long groupId,
                                                          @RequestParam(required = false) String keyword,
                                                          @RequestParam(required = false) String status,
                                                          @RequestParam(defaultValue = "1") long page,
                                                          @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(productService.products(groupId, keyword, status, page, size, false));
    }

    @GetMapping("/products/{id}")
    public ApiResponse<ProductView> detail(@PathVariable Long id) {
        return ApiResponse.ok(productService.detail(id));
    }

    @PostMapping("/products")
    @OpLog(type = "PRODUCT", target = "商品管理", detail = "新增商品")
    public ApiResponse<ProductView> create(@Valid @RequestBody SaveProductRequest request) {
        return ApiResponse.ok(productService.create(request));
    }

    @PutMapping("/products/{id}")
    @OpLog(type = "PRODUCT", target = "商品管理", detail = "编辑商品资料")
    public ApiResponse<ProductView> update(@PathVariable Long id, @Valid @RequestBody SaveProductRequest request) {
        return ApiResponse.ok(productService.update(id, request));
    }

    @PutMapping("/products/{id}/price")
    @OpLog(type = "PRODUCT", target = "商品管理", detail = "商品改价")
    public ApiResponse<ProductView> updatePrice(@PathVariable Long id, @Valid @RequestBody PriceRequest request) {
        return ApiResponse.ok(productService.updatePrice(id, request));
    }

    @PutMapping("/products/{id}/status")
    @OpLog(type = "PRODUCT", target = "商品管理", detail = "商品上下架")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        productService.updateStatus(id, request.status());
        return ApiResponse.ok();
    }

    @DeleteMapping("/products/{id}")
    @OpLog(type = "PRODUCT", target = "商品管理", detail = "删除商品")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return ApiResponse.ok();
    }

    @PutMapping("/products/sort")
    @OpLog(type = "PRODUCT", target = "商品管理", detail = "调整商品排序")
    public ApiResponse<Void> sortProducts(@Valid @RequestBody SortRequest request) {
        productService.sortProducts(request.ids());
        return ApiResponse.ok();
    }
}
