package com.anfu.crm.module.quote.service;

import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.module.product.entity.Product;
import com.anfu.crm.module.product.entity.ProductVas;
import com.anfu.crm.module.product.mapper.ProductMapper;
import com.anfu.crm.module.product.mapper.ProductVasMapper;
import com.anfu.crm.module.quote.dto.QuoteDtos.Amounts;
import com.anfu.crm.module.quote.dto.QuoteDtos.ItemRequest;
import com.anfu.crm.module.quote.dto.QuoteDtos.SaveQuoteRequest;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class QuoteCalculator {
    private final ProductMapper productMapper;
    private final ProductVasMapper vasMapper;

    public record CalculatedItem(Product product, Integer qty, BigDecimal salePrice,
                                 BigDecimal lineAmount, List<ProductVas> vas) {}

    public record Calculation(List<CalculatedItem> items, Amounts amounts) {}

    public Calculation calculate(SaveQuoteRequest request) {
        BigDecimal goods = BigDecimal.ZERO;
        BigDecimal vasMe = BigDecimal.ZERO;
        BigDecimal vasSelf = BigDecimal.ZERO;
        BigDecimal cost = BigDecimal.ZERO;
        List<CalculatedItem> calculatedItems = new ArrayList<>();
        Set<Long> seenProducts = new HashSet<>();

        for (ItemRequest input : request.items()) {
            if (!seenProducts.add(input.productId())) {
                throw new BizException(ErrorCode.BAD_REQUEST, "同一商品请合并数量，不要重复添加");
            }
            Product product = productMapper.selectById(input.productId());
            if (product == null || !"ENABLED".equals(product.getStatus())) {
                throw new BizException(ErrorCode.BAD_REQUEST, "商品不存在或已停用，请重新选品");
            }
            BigDecimal qty = BigDecimal.valueOf(input.qty());
            BigDecimal salePrice = money(input.salePrice());
            BigDecimal lineAmount = money(salePrice.multiply(qty));
            goods = goods.add(lineAmount);
            cost = cost.add(money(product.getCost()).multiply(qty));

            List<ProductVas> selectedVas = new ArrayList<>();
            if (input.vasIds() != null && !input.vasIds().isEmpty()) {
                if ("ONE_TIME".equals(product.getMode())) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "一次性商品不支持增值服务");
                }
                List<ProductVas> options = vasMapper.selectList(Wrappers.<ProductVas>lambdaQuery()
                        .eq(ProductVas::getProductId, product.getId()));
                for (Long vasId : input.vasIds()) {
                    ProductVas vas = options.stream().filter(item -> item.getId().equals(vasId)).findFirst()
                            .orElseThrow(() -> new BizException(ErrorCode.BAD_REQUEST, "增值服务与商品不匹配"));
                    selectedVas.add(vas);
                    BigDecimal amount = money(vas.getPrice()).multiply(qty);
                    if ("ME".equals(vas.getPayer())) {
                        vasMe = vasMe.add(amount);
                    } else {
                        vasSelf = vasSelf.add(amount);
                    }
                }
            }
            calculatedItems.add(new CalculatedItem(product, input.qty(), salePrice, lineAmount, selectedVas));
        }

        BigDecimal discount = money(request.discountAmount());
        BigDecimal beforeDiscount = money(goods.add(vasMe));
        if (discount.compareTo(beforeDiscount) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "优惠金额不能超过商品合计与付费给我增值服务之和");
        }
        BigDecimal total = money(beforeDiscount.subtract(discount).max(BigDecimal.ZERO));
        BigDecimal costAmount = money(cost);
        Amounts amounts = new Amounts(money(goods), money(vasMe), money(vasSelf), discount,
                total, costAmount, money(total.subtract(costAmount)));
        return new Calculation(calculatedItems, amounts);
    }

    private BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
