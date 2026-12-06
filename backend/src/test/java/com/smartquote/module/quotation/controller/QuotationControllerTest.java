package com.smartquote.module.quotation.controller;

import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.common.result.PageResult;
import com.smartquote.module.quotation.service.QuotationService;
import com.smartquote.module.quotation.vo.QuotationCompareVO;
import com.smartquote.module.quotation.vo.QuotationDetailVO;
import com.smartquote.module.quotation.vo.QuotationListItemVO;
import com.smartquote.module.quotation.vo.VersionDiffVO;
import com.smartquote.module.quotation.vo.VersionVO;
import com.smartquote.module.system.mapper.SysOperationLogMapper;
import com.smartquote.module.system.mapper.SysPermissionMapper;
import com.smartquote.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 报价接口权限、状态冲突与参数校验集成测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class QuotationControllerTest {

    private static final String BODY = """
            {"title":"某支队体能考核方案","customerId":9,
             "discountRate":0.95,"taxRate":0.13,
             "items":[{"productId":10,"qty":1,"discountRate":1.0}]}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private QuotationService quotationService;

    @MockitoBean
    private SysPermissionMapper permissionMapper;

    @MockitoBean
    private SysOperationLogMapper operationLogMapper;

    @MockitoBean
    private StringRedisTemplate stringRedisTemplate;

    private String salesAuthorization;
    private String viewerAuthorization;

    @BeforeEach
    void setUp() {
        salesAuthorization = "Bearer " + jwtUtil.generate(3L, "sales", "SALES");
        viewerAuthorization = "Bearer " + jwtUtil.generate(2L, "demo", "VIEWER");
        when(permissionMapper.selectCodesByRole(anyString())).thenAnswer(invocation -> {
            String role = invocation.getArgument(0);
            return switch (role) {
                case "SALES" -> List.of("quotation:view", "quotation:create", "quotation:update", "quotation:delete",
                        "quotation:export");
                case "VIEWER" -> List.of("quotation:view");
                default -> List.of();
            };
        });
    }

    @Test
    void shouldAllowSalesCrudAndRejectViewerWrites() throws Exception {
        QuotationDetailVO detail = new QuotationDetailVO();
        detail.setId(100L);
        when(quotationService.create(any())).thenReturn(detail);
        when(quotationService.detail(100L)).thenReturn(detail);
        when(quotationService.page(any(), any(), any(), any(), any(), eq(1L), eq(10L)))
                .thenReturn(new PageResult<>(List.of(new QuotationListItemVO()), 1, 1, 10));

        mockMvc.perform(post("/api/v1/quotations").header(HttpHeaders.AUTHORIZATION, salesAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(100));
        mockMvc.perform(get("/api/v1/quotations/100").header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/quotations").header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1));

        mockMvc.perform(post("/api/v1/quotations").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(put("/api/v1/quotations/100").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/quotations/100").header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/quotations/100/items").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":10,\"qty\":1}"))
                .andExpect(status().isForbidden());

        verify(quotationService, never()).update(any(), any());
        verify(quotationService, never()).delete(any());
    }

    @Test
    void shouldReturnStateConflictForNonDraftUpdate() throws Exception {
        when(quotationService.update(eq(100L), any()))
                .thenThrow(new BizException(ErrorCode.STATE_CONFLICT, "当前报价状态不允许编辑"));

        mockMvc.perform(put("/api/v1/quotations/100").header(HttpHeaders.AUTHORIZATION, salesAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40902));
    }

    @Test
    void shouldValidateItemQuantityAndDiscount() throws Exception {
        mockMvc.perform(post("/api/v1/quotations/100/items").header(HttpHeaders.AUTHORIZATION, salesAuthorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":10,\"qty\":0,\"discountRate\":0.5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.data.qty").value("数量必须大于 0"))
                .andExpect(jsonPath("$.data.discountRate").value("行折扣不能低于 0.700"));
        verify(quotationService, never()).addItem(any(), any());
    }

    @Test
    void shouldManageVersionsWithPermissions() throws Exception {
        VersionVO version = new VersionVO();
        version.setVersionNo(2);
        when(quotationService.createVersion(eq(100L), eq("调整数量"))).thenReturn(version);
        when(quotationService.listVersions(100L)).thenReturn(List.of(version));
        when(quotationService.compareVersions(100L, 2, 3)).thenReturn(new VersionDiffVO());

        mockMvc.perform(post("/api/v1/quotations/100/versions").header(HttpHeaders.AUTHORIZATION, salesAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"changeSummary\":\"调整数量\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.versionNo").value(2));
        mockMvc.perform(get("/api/v1/quotations/100/versions").header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].versionNo").value(2));
        mockMvc.perform(get("/api/v1/quotations/100/versions/compare?from=2&to=3")
                        .header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/quotations/100/versions").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(post("/api/v1/quotations/100/versions/2/rollback")
                        .header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isForbidden());
        verify(quotationService, never()).rollback(any(), any());
    }

    @Test
    void shouldRejectVersionCompareWithoutParams() throws Exception {
        mockMvc.perform(get("/api/v1/quotations/100/versions/compare")
                        .header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
        verify(quotationService, never()).compareVersions(any(), any(), any());
    }

    @Test
    void shouldExposeQuotationCompareEndpoint() throws Exception {
        when(quotationService.compareQuotations(List.of(100L, 101L))).thenReturn(new QuotationCompareVO());

        mockMvc.perform(get("/api/v1/quotations/compare?ids=100,101")
                        .header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isOk());

        when(quotationService.compareQuotations(any()))
                .thenThrow(new BizException(ErrorCode.PARAM_INVALID, "仅支持同一客户的报价对比"));
        mockMvc.perform(get("/api/v1/quotations/compare?ids=100,101")
                        .header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void shouldExportQuotationWithPermission() throws Exception {
        QuotationDetailVO detail = new QuotationDetailVO();
        detail.setId(100L);
        detail.setQuoteNo("Q202612060001");
        detail.setTitle("某支队体能考核方案");
        detail.setCustomerName("某支队");
        detail.setDiscountRate(BigDecimal.ONE);
        detail.setTaxRate(BigDecimal.ZERO);
        detail.setTotalAmount(BigDecimal.ZERO);
        detail.setFinalAmount(BigDecimal.ZERO);
        detail.setItems(List.of());
        when(quotationService.detail(100L)).thenReturn(detail);

        mockMvc.perform(get("/api/v1/quotations/100/export?format=pdf")
                        .header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/pdf"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("filename*=UTF-8''")));
        mockMvc.perform(get("/api/v1/quotations/100/export?format=excel")
                        .header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/quotations/100/export?format=pdf")
                        .header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/quotations/100/export?format=txt")
                        .header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }
}
