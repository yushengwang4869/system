package com.smartquote.module.customer.controller;

import com.smartquote.module.customer.service.CustomerService;
import com.smartquote.module.customer.vo.Customer360VO;
import com.smartquote.module.customer.vo.CustomerVO;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 客户接口权限与参数校验集成测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class CustomerControllerTest {

    private static final String BODY = """
            {"name":"测试单位","contactName":"张三","phone":"13800000000","level":"B"}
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

    private String adminAuthorization;
    private String salesAuthorization;
    private String viewerAuthorization;

    @BeforeEach
    void setUp() {
        adminAuthorization = "Bearer " + jwtUtil.generate(1L, "admin", "ADMIN");
        salesAuthorization = "Bearer " + jwtUtil.generate(3L, "sales", "SALES");
        viewerAuthorization = "Bearer " + jwtUtil.generate(2L, "demo", "VIEWER");
        when(permissionMapper.selectCodesByRole(anyString())).thenAnswer(invocation -> {
            String role = invocation.getArgument(0);
            return switch (role) {
                case "ADMIN" -> List.of("customer:view", "customer:create", "customer:update", "customer:delete");
                case "SALES" -> List.of("customer:view", "customer:create", "customer:update");
                case "VIEWER" -> List.of("customer:view");
                default -> List.of();
            };
        });
    }

    @Test
    void shouldAllowSalesToCreateAndRead() throws Exception {
        when(customerService.create(any())).thenReturn(20L);
        CustomerVO customer = new CustomerVO();
        customer.setId(20L);
        Customer360VO view = new Customer360VO();
        view.setCustomer(customer);
        when(customerService.view360(20L)).thenReturn(view);

        mockMvc.perform(post("/api/v1/customers").header(HttpHeaders.AUTHORIZATION, salesAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").value(20));
        mockMvc.perform(get("/api/v1/customers/20/360").header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.customer.id").value(20));
    }

    @Test
    void shouldRejectViewerWritesAndSalesDelete() throws Exception {
        mockMvc.perform(post("/api/v1/customers").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(put("/api/v1/customers/9").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/customers/9").header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/customers/9").header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isForbidden());

        verify(customerService, never()).create(any());
        verify(customerService, never()).update(any(), any());
        verify(customerService, never()).delete(any());
    }

    @Test
    void shouldAllowAdminToDelete() throws Exception {
        mockMvc.perform(delete("/api/v1/customers/9").header(HttpHeaders.AUTHORIZATION, adminAuthorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(1));
        verify(customerService).delete(9L);
    }

    @Test
    void shouldReturnFieldErrorsForInvalidCustomer() throws Exception {
        mockMvc.perform(post("/api/v1/customers").header(HttpHeaders.AUTHORIZATION, adminAuthorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"contactName\":\"\",\"phone\":\"\",\"level\":\"D\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.data.name").value("单位名称不能为空"))
                .andExpect(jsonPath("$.data.level").value("客户等级只能是 A/B/C"));
        verify(customerService, never()).create(any());
    }
}
