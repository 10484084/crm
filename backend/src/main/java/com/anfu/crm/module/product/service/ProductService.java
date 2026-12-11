package com.anfu.crm.module.product.service;

import com.anfu.crm.common.api.PageResult;
import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.module.product.dto.ProductDtos.GroupView;
import com.anfu.crm.module.product.dto.ProductDtos.PriceRequest;
import com.anfu.crm.module.product.dto.ProductDtos.ProductView;
import com.anfu.crm.module.product.dto.ProductDtos.SaveGroupRequest;
import com.anfu.crm.module.product.dto.ProductDtos.SaveProductRequest;
import com.anfu.crm.module.product.dto.ProductDtos.SpecView;
import com.anfu.crm.module.product.dto.ProductDtos.VasView;
import com.anfu.crm.module.product.entity.Product;
import com.anfu.crm.module.product.entity.ProductGroup;
import com.anfu.crm.module.product.entity.ProductSpec;
import com.anfu.crm.module.product.entity.ProductVas;
import com.anfu.crm.module.product.mapper.ProductGroupMapper;
import com.anfu.crm.module.product.mapper.ProductMapper;
import com.anfu.crm.module.product.mapper.ProductSpecMapper;
import com.anfu.crm.module.product.mapper.ProductVasMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductService {

    private static final Map<String, String> GROUP_ALIASES = Map.of(
            "打印设备", "外设配件",
            "扫码支付", "收银设备",
            "软件服务", "软件系统"
    );

    private final ProductGroupMapper groupMapper;
    private final ProductMapper productMapper;
    private final ProductVasMapper vasMapper;
    private final ProductSpecMapper specMapper;

    public List<GroupView> groups(boolean onlyEnabledProducts) {
        List<ProductGroup> groups = groupMapper.selectList(
                Wrappers.<ProductGroup>lambdaQuery().orderByAsc(ProductGroup::getSort).orderByAsc(ProductGroup::getId));
        return groups.stream()
                .map(group -> new GroupView(group.getId(), group.getName(), group.getSort(),
                        countProducts(group.getId(), onlyEnabledProducts)))
                .toList();
    }

    @Transactional
    public GroupView createGroup(SaveGroupRequest request) {
        String name = normalizeGroupName(request.name());
        ensureGroupNameAvailable(name, null);
        ProductGroup group = new ProductGroup();
        group.setName(name);
        group.setSort(request.sort() == null ? 0 : request.sort());
        groupMapper.insert(group);
        return new GroupView(group.getId(), group.getName(), group.getSort(), 0);
    }

    @Transactional
    public GroupView updateGroup(Long id, SaveGroupRequest request) {
        ProductGroup group = requireGroup(id);
        String name = normalizeGroupName(request.name());
        ensureGroupNameAvailable(name, id);
        group.setName(name);
        if (request.sort() != null) {
            group.setSort(request.sort());
        }
        group.setUpdatedAt(LocalDateTime.now());
        groupMapper.updateById(group);
        return new GroupView(group.getId(), group.getName(), group.getSort(), countProducts(id, false));
    }

    @Transactional
    public void deleteGroup(Long id) {
        requireGroup(id);
        if (groupMapper.selectCount(Wrappers.<ProductGroup>lambdaQuery()) <= 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "至少需要保留一个商品分组");
        }
        if (countProducts(id, false) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该分组下存在商品，不能删除");
        }
        groupMapper.deleteById(id);
    }

    @Transactional
    public void sortGroups(List<Long> ids) {
        for (int i = 0; i < ids.size(); i++) {
            ProductGroup group = groupMapper.selectById(ids.get(i));
            if (group != null) {
                group.setSort(i);
                groupMapper.updateById(group);
            }
        }
    }

    public PageResult<ProductView> products(Long groupId, String keyword, String status,
                                            long page, long size, boolean onlyEnabled) {
        LambdaQueryWrapper<Product> wrapper = Wrappers.lambdaQuery();
        if (groupId != null) {
            wrapper.eq(Product::getGroupId, groupId);
        }
        if (StringUtils.hasText(keyword)) {
            String like = "%" + keyword.trim() + "%";
            wrapper.and(w -> w.like(Product::getName, like)
                    .or().like(Product::getBrandCn, like)
                    .or().like(Product::getBrandEn, like)
                    .or().like(Product::getModel, like));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(Product::getStatus, status);
        }
        if (onlyEnabled) {
            wrapper.eq(Product::getStatus, "ENABLED");
        }
        wrapper.orderByAsc(Product::getSort).orderByDesc(Product::getId);
        Page<Product> result = productMapper.selectPage(
                new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100)), wrapper);
        Map<Long, String> groupNames = groupNameMap();
        List<ProductView> views = result.getRecords().stream()
                .map(product -> toView(product, groupNames.get(product.getGroupId())))
                .toList();
        return new PageResult<>(views, result.getTotal(), page, size);
    }

    public ProductView detail(Long id) {
        Product product = requireProduct(id);
        ProductGroup group = groupMapper.selectById(product.getGroupId());
        return toView(product, group == null ? null : group.getName());
    }

    @Transactional
    public ProductView create(SaveProductRequest request) {
        requireGroup(request.groupId());
        Product product = new Product();
        applyRequest(product, request);
        product.setSort(request.sort() == null ? 0 : request.sort());
        product.setVersion(0);
        productMapper.insert(product);
        replaceVasAndSpecs(product, request);
        return detail(product.getId());
    }

    @Transactional
    public ProductView update(Long id, SaveProductRequest request) {
        Product product = requireProduct(id);
        requireGroup(request.groupId());
        applyRequest(product, request);
        if (request.sort() != null) {
            product.setSort(request.sort());
        }
        product.setUpdatedAt(LocalDateTime.now());
        productMapper.updateById(product);
        replaceVasAndSpecs(product, request);
        return detail(id);
    }

    @Transactional
    public ProductView updatePrice(Long id, PriceRequest request) {
        Product product = requireProduct(id);
        if (request.cost().compareTo(request.price()) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "成本价不能高于零售价");
        }
        product.setCost(request.cost());
        product.setPrice(request.price());
        product.setUpdatedAt(LocalDateTime.now());
        productMapper.updateById(product);
        return detail(id);
    }

    @Transactional
    public void updateStatus(Long id, String status) {
        Product product = requireProduct(id);
        product.setStatus(status);
        product.setUpdatedAt(LocalDateTime.now());
        productMapper.updateById(product);
    }

    @Transactional
    public void delete(Long id) {
        requireProduct(id);
        productMapper.deleteById(id);
    }

    @Transactional
    public void sortProducts(List<Long> ids) {
        for (int i = 0; i < ids.size(); i++) {
            Product product = productMapper.selectById(ids.get(i));
            if (product != null) {
                product.setSort(i);
                productMapper.updateById(product);
            }
        }
    }

    private void applyRequest(Product product, SaveProductRequest request) {
        product.setGroupId(request.groupId());
        product.setName(request.name().trim());
        product.setBrandCn(request.brandCn());
        product.setBrandEn(request.brandEn());
        product.setModel(request.model());
        product.setTag(request.tag());
        product.setMode(StringUtils.hasText(request.mode()) ? request.mode() : "ONE_TIME");
        product.setUnit(resolveUnit(product.getMode(), request.unit()));
        product.setCost(request.cost() == null ? BigDecimal.ZERO : request.cost());
        product.setPrice(request.price());
        product.setChannelPrice(request.channelPrice());
        product.setStatus(StringUtils.hasText(request.status()) ? request.status() : "ENABLED");
        product.setImageUrl(request.imageUrl());
        product.setRemark(request.remark());
    }

    private String resolveUnit(String mode, String unit) {
        if (StringUtils.hasText(unit)) {
            return unit;
        }
        return switch (mode) {
            case "YEARLY" -> "年";
            case "BUYOUT" -> "套";
            default -> "件";
        };
    }

    private void replaceVasAndSpecs(Product product, SaveProductRequest request) {
        vasMapper.delete(Wrappers.<ProductVas>lambdaQuery().eq(ProductVas::getProductId, product.getId()));
        specMapper.delete(Wrappers.<ProductSpec>lambdaQuery().eq(ProductSpec::getProductId, product.getId()));

        if (!"ONE_TIME".equals(product.getMode()) && request.vas() != null) {
            int index = 0;
            for (var item : request.vas()) {
                ProductVas vas = new ProductVas();
                vas.setProductId(product.getId());
                vas.setName(item.name());
                vas.setPayer(StringUtils.hasText(item.payer()) ? item.payer() : "ME");
                vas.setBilling(item.billing());
                vas.setPrice(item.price());
                vas.setSort(index++);
                vasMapper.insert(vas);
            }
        }
        if (request.specs() != null) {
            int index = 0;
            for (var item : request.specs()) {
                ProductSpec spec = new ProductSpec();
                spec.setProductId(product.getId());
                spec.setName(item.name());
                spec.setSpecValue(item.specValue());
                spec.setSort(index++);
                specMapper.insert(spec);
            }
        }
    }

    public ProductView toView(Product product, String groupName) {
        List<VasView> vasViews = vasMapper.selectList(Wrappers.<ProductVas>lambdaQuery()
                        .eq(ProductVas::getProductId, product.getId())
                        .orderByAsc(ProductVas::getSort))
                .stream().map(vas -> new VasView(vas.getId(), vas.getName(), vas.getPayer(),
                        vas.getBilling(), vas.getPrice(), vas.getSort())).toList();
        List<SpecView> specViews = specMapper.selectList(Wrappers.<ProductSpec>lambdaQuery()
                        .eq(ProductSpec::getProductId, product.getId())
                        .orderByAsc(ProductSpec::getSort))
                .stream().map(spec -> new SpecView(spec.getId(), spec.getName(),
                        spec.getSpecValue(), spec.getSort())).toList();
        return new ProductView(product.getId(), product.getGroupId(), groupName, product.getName(),
                product.getBrandCn(), product.getBrandEn(), product.getModel(), product.getTag(),
                product.getMode(), product.getUnit(), product.getCost(), product.getPrice(),
                product.getChannelPrice(), product.getStatus(), product.getImageUrl(), product.getRemark(),
                product.getSort(), vasViews, specViews);
    }

    private Map<Long, String> groupNameMap() {
        return groupMapper.selectList(Wrappers.<ProductGroup>lambdaQuery()).stream()
                .collect(Collectors.toMap(ProductGroup::getId, ProductGroup::getName, (a, b) -> a, HashMap::new));
    }

    private long countProducts(Long groupId, boolean onlyEnabled) {
        LambdaQueryWrapper<Product> wrapper = Wrappers.<Product>lambdaQuery().eq(Product::getGroupId, groupId);
        if (onlyEnabled) {
            wrapper.eq(Product::getStatus, "ENABLED");
        }
        return productMapper.selectCount(wrapper);
    }

    private ProductGroup requireGroup(Long id) {
        ProductGroup group = groupMapper.selectById(id);
        if (group == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品分组不存在");
        }
        return group;
    }

    private Product requireProduct(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在");
        }
        return product;
    }

    private String normalizeGroupName(String raw) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请输入分组名称");
        }
        return GROUP_ALIASES.getOrDefault(name, name);
    }

    private void ensureGroupNameAvailable(String name, Long excludeId) {
        LambdaQueryWrapper<ProductGroup> wrapper = Wrappers.<ProductGroup>lambdaQuery().eq(ProductGroup::getName, name);
        if (excludeId != null) {
            wrapper.ne(ProductGroup::getId, excludeId);
        }
        if (groupMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "分组名称已存在");
        }
    }
}
