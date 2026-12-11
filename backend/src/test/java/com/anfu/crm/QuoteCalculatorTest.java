package com.anfu.crm;

import com.anfu.crm.common.error.BizException;
import com.anfu.crm.module.product.entity.Product;
import com.anfu.crm.module.product.entity.ProductVas;
import com.anfu.crm.module.product.mapper.ProductMapper;
import com.anfu.crm.module.product.mapper.ProductVasMapper;
import com.anfu.crm.module.quote.dto.QuoteDtos.ItemRequest;
import com.anfu.crm.module.quote.dto.QuoteDtos.SaveQuoteRequest;
import com.anfu.crm.module.quote.service.QuoteCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuoteCalculatorTest {
    @Mock
    private ProductMapper productMapper;
    @Mock
    private ProductVasMapper vasMapper;
    private QuoteCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new QuoteCalculator(productMapper, vasMapper);
    }

    @Test
    void calculatesGoodsVasDiscountCostAndProfitOnServer() {
        Product product = new Product();
        product.setId(1L);
        product.setName("年费软件");
        product.setStatus("ENABLED");
        product.setMode("YEARLY");
        product.setCost(new BigDecimal("300"));
        product.setPrice(new BigDecimal("600"));
        ProductVas me = vas(11L, "部署服务", "ME", "100");
        ProductVas self = vas(12L, "客户域名", "CUSTOMER", "80");
        when(productMapper.selectById(1L)).thenReturn(product);
        when(vasMapper.selectList(any())).thenReturn(List.of(me, self));

        SaveQuoteRequest request = new SaveQuoteRequest(1L, new BigDecimal("50"),
                List.of(new ItemRequest(1L, 2, new BigDecimal("500"), List.of(11L, 12L))), null);
        var result = calculator.calculate(request).amounts();

        assertThat(result.goodsAmount()).isEqualByComparingTo("1000.00");
        assertThat(result.vasMeAmount()).isEqualByComparingTo("200.00");
        assertThat(result.vasSelfAmount()).isEqualByComparingTo("160.00");
        assertThat(result.totalAmount()).isEqualByComparingTo("1150.00");
        assertThat(result.costAmount()).isEqualByComparingTo("600.00");
        assertThat(result.profitAmount()).isEqualByComparingTo("550.00");
    }

    @Test
    void rejectsExcessiveDiscountAndDisabledProduct() {
        Product product = new Product();
        product.setId(1L);
        product.setStatus("ENABLED");
        product.setMode("ONE_TIME");
        product.setCost(new BigDecimal("100"));
        when(productMapper.selectById(1L)).thenReturn(product);
        SaveQuoteRequest excessive = new SaveQuoteRequest(1L, new BigDecimal("201"),
                List.of(new ItemRequest(1L, 1, new BigDecimal("200"), List.of())), null);
        assertThatThrownBy(() -> calculator.calculate(excessive)).isInstanceOf(BizException.class)
                .hasMessageContaining("优惠金额不能超过");

        product.setStatus("DISABLED");
        SaveQuoteRequest disabled = new SaveQuoteRequest(1L, BigDecimal.ZERO,
                List.of(new ItemRequest(1L, 1, new BigDecimal("200"), List.of())), null);
        assertThatThrownBy(() -> calculator.calculate(disabled)).isInstanceOf(BizException.class)
                .hasMessageContaining("已停用");
    }

    private ProductVas vas(Long id, String name, String payer, String price) {
        ProductVas vas = new ProductVas();
        vas.setId(id);
        vas.setProductId(1L);
        vas.setName(name);
        vas.setPayer(payer);
        vas.setPrice(new BigDecimal(price));
        return vas;
    }
}
