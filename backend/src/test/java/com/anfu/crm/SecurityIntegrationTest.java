package com.anfu.crm;

import com.anfu.crm.module.product.entity.Product;
import com.anfu.crm.module.product.mapper.ProductMapper;
import com.anfu.crm.module.user.entity.SysUser;
import com.anfu.crm.module.user.mapper.SysUserMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:crm-security;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.servlet.multipart.max-file-size=1KB",
        "spring.servlet.multipart.max-request-size=2KB"
})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class SecurityIntegrationTest {
    private static final String SIGNATURE = "data:image/png;base64,iVBORw0KGgo=";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ProductMapper productMapper;
    @Autowired
    private SysUserMapper userMapper;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private String salesToken;
    private String adminToken;
    private Long productId;

    @BeforeEach
    void setUp() throws Exception {
        salesToken = login("18653302264", "123456");
        adminToken = login("admin", "admin");
        Product product = new Product();
        product.setGroupId(1L);
        product.setName("安全测试商品");
        product.setMode("ONE_TIME");
        product.setUnit("套");
        product.setCost(new BigDecimal("300.00"));
        product.setPrice(new BigDecimal("1000.00"));
        product.setStatus("ENABLED");
        product.setSort(0);
        product.setDeleted(false);
        product.setVersion(0);
        productMapper.insert(product);
        productId = product.getId();
    }

    @Test
    void requiresAuthenticationAndAdminRole() throws Exception {
        mockMvc.perform(get("/api/mobile/customers"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(salesToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void preventsCrossOwnerReadAndMutation() throws Exception {
        long customerId = createCustomer("归属安全测试门店");
        long quoteId = createQuote(customerId);
        long contractId = createContract(customerId).at("/data/id").asLong();
        createUser("13900000001", "第二业务员");
        String otherToken = login("13900000001", "123456");

        mockMvc.perform(get("/api/mobile/customers/{id}", customerId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/mobile/quotes/{id}", quoteId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/mobile/contracts/{id}", contractId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/mobile/quotes/{id}", quoteId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                        .contentType(MediaType.APPLICATION_JSON).content(quoteBody(customerId)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/mobile/contracts/{id}/sales-sign", contractId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("signatureData", SIGNATURE))))
                .andExpect(status().isForbidden());

        JsonNode list = successful(get("/api/mobile/customers")
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)));
        assertThat(list.at("/data/total").asLong()).isZero();
    }

    @Test
    void publicContractHidesInternalDataAndValidatesCodeAndSignature() throws Exception {
        long customerId = createCustomer("公开合同安全测试门店");
        createQuote(customerId);
        JsonNode contract = createContract(customerId);
        long contractId = contract.at("/data/id").asLong();
        String contractNo = contract.at("/data/contractNo").asText();
        String code = successful(post("/api/mobile/contracts/{id}/sign-link", contractId)
                .header(HttpHeaders.AUTHORIZATION, bearer(salesToken))).at("/data/code").asText();

        mockMvc.perform(get("/api/public/contracts/sign").param("sign", contractNo).param("code", "wrong-code"))
                .andExpect(status().isConflict());

        JsonNode publicContract = successful(get("/api/public/contracts/sign")
                .param("sign", contractNo).param("code", code));
        assertThat(publicContract.toString()).doesNotContain(
                "costAmount", "profitAmount", "costPrice", "11010519491231002X", "13800000000");
        assertThat(publicContract.at("/data/signerIdCard").asText()).contains("*");
        assertThat(publicContract.at("/data/signerPhone").asText()).isEqualTo("138****0000");
        assertThat(publicContract.at("/data/amounts/totalAmount").decimalValue()).isEqualByComparingTo("1840.00");

        mockMvc.perform(post("/api/public/contracts/sign")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "contractNo", contractNo, "code", code,
                                "signatureData", "data:image/png;base64,not-base64"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("请提供有效的手写签名图片"));
        successful(get("/api/public/contracts/sign").param("sign", contractNo).param("code", code));
    }

    @Test
    void rateLimitsLoginAndPublicSignGuessing() throws Exception {
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/mobile/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "phone", "13999999999", "password", "wrong-password"))))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/mobile/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "phone", "13999999999", "password", "wrong-password"))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("登录尝试过于频繁，请15分钟后再试"));

        for (int i = 0; i < 10; i++) {
            mockMvc.perform(get("/api/public/contracts/sign")
                            .param("sign", "HT-RATE-LIMIT").param("code", "guess-" + i))
                    .andExpect(status().isConflict());
        }
        mockMvc.perform(get("/api/public/contracts/sign")
                        .param("sign", "HT-RATE-LIMIT").param("code", "one-more-guess"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("签署链接访问过于频繁，请1分钟后再试"));
    }

    @Test
    void successfulLoginResetsFailureCount() throws Exception {
        for (int round = 0; round < 2; round++) {
            for (int i = 0; i < 4; i++) {
                mockMvc.perform(post("/api/mobile/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                        "phone", "18653302264", "password", "wrong-password"))))
                        .andExpect(status().isUnauthorized());
            }
            assertThat(login("18653302264", "123456")).isNotBlank();
        }
    }

    @Test
    void rejectsUnsupportedOversizedAndForgedUploads() throws Exception {
        MockMultipartFile unsupported = new MockMultipartFile("file", "leads.txt", "text/plain",
                "字号名称,经营场所\n测试门店,山东省淄博市张店区测试路1号".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/admin/leads/import/preview").file(unsupported)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("仅支持 .xlsx、.xls、.csv 文件"));

        MockMultipartFile forged = new MockMultipartFile("file", "leads.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "not an excel file".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/admin/leads/import/preview").file(forged)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("文件内容与扩展名不匹配"));

        MockMultipartFile oversized = new MockMultipartFile("file", "leads.csv", "text/csv", new byte[2048]);
        mockMvc.perform(multipart("/api/admin/leads/import/preview").file(oversized)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().is(413))
                .andExpect(jsonPath("$.message").value("文件大小超过限制"));

        MockMultipartFile valid = new MockMultipartFile("file", "leads.csv", "text/csv",
                "统一社会信用代码,字号名称,经营场所,经营者姓名\n91370303TEST000001,安全导入门店,山东省淄博市张店区安全路1号,张三"
                        .getBytes(StandardCharsets.UTF_8));
        JsonNode preview = successful(multipart("/api/admin/leads/import/preview").file(valid)
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)));
        assertThat(preview.at("/data/importable").asInt()).isEqualTo(1);
    }

    @Test
    void bindsSearchParametersAndRejectsFrozenUserTokens() throws Exception {
        createCustomer("注入测试门店");
        JsonNode injection = successful(get("/api/mobile/customers")
                .header(HttpHeaders.AUTHORIZATION, bearer(salesToken))
                .param("keyword", "' OR 1=1 --"));
        assertThat(injection.at("/data/total").asLong()).isZero();

        SysUser frozen = createUser("13900000002", "冻结测试业务员");
        String frozenToken = login(frozen.getPhone(), "123456");
        frozen.setStatus("FROZEN");
        userMapper.updateById(frozen);
        mockMvc.perform(get("/api/mobile/customers").header(HttpHeaders.AUTHORIZATION, bearer(frozenToken)))
                .andExpect(status().isUnauthorized());
    }

    private SysUser createUser(String phone, String name) {
        SysUser user = new SysUser();
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode("123456"));
        user.setName(name);
        user.setRole("SALES");
        user.setStatus("ACTIVE");
        user.setRealName(name);
        user.setIdVerified(true);
        user.setTokenVersion(0);
        userMapper.insert(user);
        return user;
    }

    private long createCustomer(String name) throws Exception {
        JsonNode response = successful(post("/api/mobile/customers")
                .header(HttpHeaders.AUTHORIZATION, bearer(salesToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "name", name, "contact", "测试联系人", "phone", "13800000000",
                        "address", "山东省淄博市张店区测试路1号"))));
        return response.at("/data/id").asLong();
    }

    private long createQuote(long customerId) throws Exception {
        JsonNode response = successful(post("/api/mobile/quotes")
                .header(HttpHeaders.AUTHORIZATION, bearer(salesToken))
                .contentType(MediaType.APPLICATION_JSON).content(quoteBody(customerId)));
        return response.at("/data/id").asLong();
    }

    private JsonNode createContract(long customerId) throws Exception {
        return successful(post("/api/mobile/contracts")
                .header(HttpHeaders.AUTHORIZATION, bearer(salesToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "customerId", customerId,
                        "signerName", "安全测试签约人",
                        "signerIdCard", "11010519491231002X",
                        "signerPhone", "13800000000",
                        "signerAddress", "山东省淄博市测试地址",
                        "payType", "暂不约定"))));
    }

    private String quoteBody(long customerId) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "customerId", customerId, "discountAmount", new BigDecimal("160.00"),
                "items", List.of(Map.of("productId", productId, "qty", 2,
                        "salePrice", new BigDecimal("1000.00"), "vasIds", List.of()))));
    }

    private String login(String phone, String password) throws Exception {
        JsonNode response = successful(post("/api/mobile/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("phone", phone, "password", password))));
        return response.at("/data/accessToken").asText();
    }

    private JsonNode successful(MockHttpServletRequestBuilder builder) throws Exception {
        String content = mockMvc.perform(builder)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(content);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
