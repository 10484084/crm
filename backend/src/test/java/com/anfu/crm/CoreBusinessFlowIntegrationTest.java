package com.anfu.crm;

import com.anfu.crm.module.product.entity.Product;
import com.anfu.crm.module.product.mapper.ProductMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:crm-core-flow;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class CoreBusinessFlowIntegrationTest {
    private static final String SIGNATURE = "data:image/png;base64,iVBORw0KGgo=";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ProductMapper productMapper;

    private String accessToken;
    private Long productId;

    @BeforeEach
    void setUp() throws Exception {
        accessToken = login("18653302264", "123456");
        Product product = new Product();
        product.setGroupId(1L);
        product.setName("集成测试商品");
        product.setBrandCn("安付");
        product.setModel("AF-TEST");
        product.setMode("ONE_TIME");
        product.setUnit("套");
        product.setCost(new BigDecimal("400.00"));
        product.setPrice(new BigDecimal("1280.00"));
        product.setStatus("ENABLED");
        product.setSort(0);
        product.setDeleted(false);
        product.setVersion(0);
        productMapper.insert(product);
        productId = product.getId();
    }

    @Test
    void completesQuoteContractAndDualSignatureFlow() throws Exception {
        long customerId = createCustomer("双方签署测试门店");
        long quoteId = createQuote(customerId, "160");

        JsonNode updatedQuote = successful(put("/api/mobile/quotes/{id}", quoteId)
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .content(quoteBody(customerId, "200")));
        assertThat(updatedQuote.at("/data/status").asText()).isEqualTo("SENT");
        assertThat(updatedQuote.at("/data/totalAmount").decimalValue()).isEqualByComparingTo("2360.00");
        assertThat(updatedQuote.at("/data/costAmount").decimalValue()).isEqualByComparingTo("800.00");
        assertThat(updatedQuote.at("/data/profitAmount").decimalValue()).isEqualByComparingTo("1560.00");
        assertThat(updatedQuote.at("/data/changes/0/oldTotal").decimalValue()).isEqualByComparingTo("2400.00");
        assertThat(updatedQuote.at("/data/changes/0/newTotal").decimalValue()).isEqualByComparingTo("2360.00");

        JsonNode contract = createContract(customerId);
        long contractId = contract.at("/data/id").asLong();
        String contractNo = contract.at("/data/contractNo").asText();
        assertThat(contract.at("/data/quoteId").asLong()).isEqualTo(quoteId);
        assertThat(contract.at("/data/status").asText()).isEqualTo("PENDING_CUSTOMER");
        assertThat(contract.at("/data/totalAmount").decimalValue()).isEqualByComparingTo("2360.00");
        assertThat(contract.at("/data/signerIdCardMasked").asText()).isNotEqualTo("11010519491231002X");

        JsonNode signLink = successful(post("/api/mobile/contracts/{id}/sign-link", contractId)
                .header(HttpHeaders.AUTHORIZATION, bearer()));
        String code = signLink.at("/data/code").asText();
        assertThat(code).hasSizeGreaterThanOrEqualTo(32);

        JsonNode publicContract = successful(get("/api/public/contracts/sign")
                .param("sign", contractNo).param("code", code));
        assertThat(publicContract.at("/data/contractNo").asText()).isEqualTo(contractNo);
        assertThat(publicContract.at("/data/items/0/salePrice").decimalValue()).isEqualByComparingTo("1280.00");
        assertThat(publicContract.at("/data/amounts/totalAmount").decimalValue()).isEqualByComparingTo("2360.00");

        JsonNode clientSign = successful(post("/api/public/contracts/sign")
                .content(clientSignBody(contractNo, code)));
        assertThat(clientSign.at("/data/status").asText()).isEqualTo("PENDING_SALES");

        mockMvc.perform(post("/api/public/contracts/sign").contentType(MediaType.APPLICATION_JSON)
                        .content(clientSignBody(contractNo, code)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("链接无效或合同状态已变更"));

        JsonNode salesSign = successful(post("/api/mobile/contracts/{id}/sales-sign", contractId)
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .content(objectMapper.writeValueAsString(Map.of("signatureData", SIGNATURE))));
        assertThat(salesSign.at("/data/status").asText()).isEqualTo("ACTIVE");

        JsonNode activeContract = successful(get("/api/mobile/contracts/{id}", contractId)
                .header(HttpHeaders.AUTHORIZATION, bearer()));
        assertThat(activeContract.at("/data/status").asText()).isEqualTo("ACTIVE");
        assertThat(activeContract.at("/data/signatures").size()).isEqualTo(2);

        JsonNode customer = successful(get("/api/mobile/customers/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, bearer()));
        assertThat(customer.at("/data/customer/status").asText()).isEqualTo("SIGNED");

        mockMvc.perform(get("/api/public/contracts/sign").param("sign", contractNo).param("code", code))
                .andExpect(status().isConflict());
    }

    @Test
    void voidingContractRestoresCustomerAndRejectsSecondVoid() throws Exception {
        long customerId = createCustomer("合同作废测试门店");
        createQuote(customerId, "160");
        long contractId = createContract(customerId).at("/data/id").asLong();

        successful(post("/api/mobile/contracts/{id}/void", contractId)
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .content(objectMapper.writeValueAsString(Map.of("reason", "客户取消", "memo", "测试作废"))));

        JsonNode customer = successful(get("/api/mobile/customers/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, bearer()));
        assertThat(customer.at("/data/customer/status").asText()).isEqualTo("FOLLOWING");

        mockMvc.perform(post("/api/mobile/contracts/{id}/void", contractId)
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "客户取消"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("该合同已作废"));
    }

    private long createCustomer(String name) throws Exception {
        JsonNode response = successful(post("/api/mobile/customers")
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .content(objectMapper.writeValueAsString(Map.of(
                        "name", name, "contact", "测试联系人", "phone", "13800000000",
                        "province", "山东省", "city", "淄博市", "district", "桓台县",
                        "address", "测试地址", "source", "集成测试"))));
        assertThat(response.at("/data/status").asText()).isEqualTo("FOLLOWING");
        return response.at("/data/id").asLong();
    }

    private long createQuote(long customerId, String discount) throws Exception {
        JsonNode preview = successful(post("/api/mobile/quotes/preview")
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .content(quoteBody(customerId, discount)));
        BigDecimal expectedTotal = new BigDecimal("2560.00").subtract(new BigDecimal(discount));
        assertThat(preview.at("/data/goodsAmount").decimalValue()).isEqualByComparingTo("2560.00");
        assertThat(preview.at("/data/totalAmount").decimalValue()).isEqualByComparingTo(expectedTotal);

        JsonNode created = successful(post("/api/mobile/quotes")
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .content(quoteBody(customerId, discount)));
        assertThat(created.at("/data/status").asText()).isEqualTo("DRAFT");
        assertThat(created.at("/data/totalAmount").decimalValue()).isEqualByComparingTo(expectedTotal);
        assertThat(created.at("/data/items/0/qty").asInt()).isEqualTo(2);
        return created.at("/data/id").asLong();
    }

    private JsonNode createContract(long customerId) throws Exception {
        return successful(post("/api/mobile/contracts")
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .content(objectMapper.writeValueAsString(Map.of(
                        "customerId", customerId,
                        "signerName", "测试签约人",
                        "signerIdCard", "11010519491231002X",
                        "signerPhone", "13800000000",
                        "signerAddress", "山东省淄博市测试地址",
                        "payType", "暂不约定"))));
    }

    private String quoteBody(long customerId, String discount) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "customerId", customerId,
                "discountAmount", new BigDecimal(discount),
                "items", List.of(Map.of("productId", productId, "qty", 2,
                        "salePrice", new BigDecimal("1280.00"), "vasIds", List.of())),
                "remark", "核心流程集成测试"));
    }

    private String clientSignBody(String contractNo, String code) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "contractNo", contractNo, "code", code, "signatureData", SIGNATURE));
    }

    private String login(String phone, String password) throws Exception {
        JsonNode response = successful(post("/api/mobile/auth/login")
                .content(objectMapper.writeValueAsString(Map.of("phone", phone, "password", password))));
        return response.at("/data/accessToken").asText();
    }

    private JsonNode successful(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder)
            throws Exception {
        String content = mockMvc.perform(builder.contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(content);
    }

    private String bearer() {
        return "Bearer " + accessToken;
    }
}
