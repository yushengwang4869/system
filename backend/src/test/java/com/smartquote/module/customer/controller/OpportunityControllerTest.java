package com.smartquote.module.customer.controller;

import com.smartquote.common.result.PageResult;
import com.smartquote.module.customer.service.CustomerService;
import com.smartquote.module.customer.vo.OpportunityVO;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 商机接口权限、阶段校验与阶段变更集成测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpportunityControllerTest {

    private static final String BODY = """
            {"customerId":9,"name":"考核平台采购","stage":"INITIAL","estimatedAmount":5000}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomerService customerService;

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
                case "SALES" -> List.of("customer:view", "customer:opportunity");
                case "VIEWER" -> List.of("customer:view");
                default -> List.of();
            };
        });
    }

    @Test
    void shouldAllowSalesToManageOpportunities() throws Exception {
        when(customerService.createOpportunity(any())).thenReturn(80L);
        OpportunityVO opportunity = new OpportunityVO();
        opportunity.setId(80L);
        when(customerService.opportunityPage(null, null, null, 1, 10))
                .thenReturn(new PageResult<>(List.of(opportunity), 1, 1, 10));

        mockMvc.perform(post("/api/v1/opportunities").header(HttpHeaders.AUTHORIZATION, salesAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").value(80));
        mockMvc.perform(get("/api/v1/opportunities").header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1));
        mockMvc.perform(put("/api/v1/opportunities/80/stage").header(HttpHeaders.AUTHORIZATION, salesAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stage\":\"QUOTING\"}"))
                .andExpect(status().isOk());

        verify(customerService).createOpportunity(any());
        verify(customerService).updateOpportunityStage(80L, "QUOTING");
    }

    @Test
    void shouldRejectViewerWrites() throws Exception {
        mockMvc.perform(post("/api/v1/opportunities").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(put("/api/v1/opportunities/80").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/opportunities/80/stage").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stage\":\"WON\"}"))
                .andExpect(status().isForbidden());

        verify(customerService, never()).createOpportunity(any());
        verify(customerService, never()).updateOpportunity(any(), any());
        verify(customerService, never()).updateOpportunityStage(any(), any());
    }

    @Test
    void shouldValidateStageEnum() throws Exception {
        mockMvc.perform(put("/api/v1/opportunities/80/stage").header(HttpHeaders.AUTHORIZATION, salesAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stage\":\"DONE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.data.stage")
                        .value("商机阶段只能是 INITIAL/NEED_CONFIRMED/QUOTING/WON/LOST"));
        verify(customerService, never()).updateOpportunityStage(any(), any());
    }
}
