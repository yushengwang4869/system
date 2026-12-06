package com.smartquote.module.quotation.controller;

import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.quotation.service.QuotationShareService;
import com.smartquote.module.quotation.vo.ShareVO;
import com.smartquote.module.quotation.vo.SharedQuotationVO;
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
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ShareControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private QuotationShareService shareService;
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
                case "SALES" -> List.of("quotation:view", "quotation:share");
                case "VIEWER" -> List.of("quotation:view");
                default -> List.of();
            };
        });
    }

    @Test
    void shouldRequireSharePermissionAndValidateLimits() throws Exception {
        ShareVO share = new ShareVO();
        share.setToken("random-token");
        share.setUrl("/share/random-token");
        share.setMaxVisits(50);
        when(shareService.create(eq(100L), any())).thenReturn(share);

        mockMvc.perform(post("/api/v1/quotations/100/share")
                        .header(HttpHeaders.AUTHORIZATION, salesAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").value("/share/random-token"));
        mockMvc.perform(post("/api/v1/quotations/100/share")
                        .header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(post("/api/v1/quotations/100/share")
                        .header(HttpHeaders.AUTHORIZATION, salesAuthorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expiresInHours\":0,\"maxVisits\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void shouldAllowPublicViewWithoutTokenAndHideInternalFields() throws Exception {
        SharedQuotationVO detail = new SharedQuotationVO();
        detail.setQuoteNo("Q202612060001");
        detail.setTitle("公开方案");
        detail.setCompanyName("智选报价云");
        detail.setCompanyPhone("");
        detail.setCustomerName("某支队");
        detail.setDiscountRate(BigDecimal.ONE);
        detail.setFinalAmount(new BigDecimal("100.00"));
        detail.setItems(List.of());
        when(shareService.view("public-token")).thenReturn(detail);

        mockMvc.perform(get("/api/v1/share/public-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quoteNo").value("Q202612060001"))
                .andExpect(jsonPath("$.data.remark").doesNotExist())
                .andExpect(jsonPath("$.data.costPrice").doesNotExist())
                .andExpect(jsonPath("$.data.ownerId").doesNotExist())
                .andExpect(jsonPath("$.data.totalAmount").doesNotExist());
    }

    @Test
    void shouldAllowPublicPdfAndReturnUnifiedInvalidState() throws Exception {
        when(shareService.export("public-token")).thenReturn(ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF).body("%PDF-test".getBytes()));
        mockMvc.perform(get("/api/v1/share/public-token/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        when(shareService.view("expired-token"))
                .thenThrow(new BizException(ErrorCode.STATE_CONFLICT, "链接已失效"));
        mockMvc.perform(get("/api/v1/share/expired-token"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40902))
                .andExpect(jsonPath("$.msg").value("链接已失效"));
        verify(shareService, never()).create(any(), any());
    }
}
