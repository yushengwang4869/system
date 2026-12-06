package com.smartquote.module.product.controller;

import com.smartquote.common.result.PageResult;
import com.smartquote.module.product.service.CategoryService;
import com.smartquote.module.product.service.ProductService;
import com.smartquote.module.system.entity.SysOperationLog;
import com.smartquote.module.system.mapper.SysOperationLogMapper;
import com.smartquote.module.system.mapper.SysPermissionMapper;
import com.smartquote.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 商品接口权限、参数校验与操作日志集成测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class ProductControllerTest {

    private static final String CATEGORY_BODY = """
            {"parentId":0,"name":"测试分类","sort":1,"status":1}
            """;
    private static final String PRODUCT_BODY = """
            {"code":"P-WEB-001","categoryId":1,"name":"测试商品","unit":"套",
             "basePrice":100.00,"costPrice":50.00,"minQty":1,"maxQty":10,"status":1}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private CategoryService categoryService;

    @MockitoBean
    private SysPermissionMapper permissionMapper;

    @MockitoBean
    private SysOperationLogMapper operationLogMapper;

    @MockitoBean
    private StringRedisTemplate stringRedisTemplate;

    private String adminAuthorization;
    private String viewerAuthorization;

    @BeforeEach
    void setUp() {
        adminAuthorization = authorization(1L, "admin", "ADMIN");
        viewerAuthorization = authorization(2L, "demo", "VIEWER");
        when(permissionMapper.selectCodesByRole(anyString())).thenAnswer(invocation -> {
            String role = invocation.getArgument(0);
            if ("ADMIN".equals(role)) {
                return List.of("product:view", "product:create", "product:update",
                        "product:delete", "product:category");
            }
            if ("VIEWER".equals(role)) {
                return List.of("product:view");
            }
            return List.of();
        });
    }

    @Test
    void shouldAllowViewerToReadButRejectAllWrites() throws Exception {
        when(productService.page(null, null, null, null, 1, 1, 20))
                .thenReturn(new PageResult<>(List.of(), 0, 1, 20));

        mockMvc.perform(get("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1));
        mockMvc.perform(get("/api/v1/products").param("status", "1").param("size", "20")
                        .header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1));

        mockMvc.perform(post("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(CATEGORY_BODY))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(put("/api/v1/categories/1").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(CATEGORY_BODY))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/categories/1").header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/products").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUCT_BODY))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(put("/api/v1/products/1").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUCT_BODY))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/products/1").header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/products/1/status").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":0}"))
                .andExpect(status().isForbidden());

        verify(categoryService, never()).create(any());
        verify(categoryService, never()).update(any(), any());
        verify(categoryService, never()).delete(any());
        verify(productService, never()).create(any());
        verify(productService, never()).update(any(), any());
        verify(productService, never()).delete(any());
        verify(productService, never()).updateStatus(any(), any());
        ArgumentCaptor<SysOperationLog> logCaptor = ArgumentCaptor.forClass(SysOperationLog.class);
        verify(operationLogMapper, times(7)).insert(logCaptor.capture());
        assertThat(logCaptor.getAllValues()).extracting(SysOperationLog::getAction)
                .containsExactly("新增分类", "编辑分类", "删除分类", "新增商品", "编辑商品", "删除商品", "商品上下架");
    }

    @Test
    void shouldAllowViewerToReadPriceHistory() throws Exception {
        when(productService.priceHistory(1001L)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/products/1001/price-history")
                        .header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    void shouldAllowAdminWritesAndRecordOperationLogs() throws Exception {
        when(categoryService.create(any())).thenReturn(12L);
        when(productService.create(any())).thenReturn(88L);

        mockMvc.perform(post("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, adminAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(CATEGORY_BODY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").value(12));
        mockMvc.perform(put("/api/v1/categories/12").header(HttpHeaders.AUTHORIZATION, adminAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(CATEGORY_BODY))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/categories/12").header(HttpHeaders.AUTHORIZATION, adminAuthorization))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/products").header(HttpHeaders.AUTHORIZATION, adminAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUCT_BODY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").value(88));
        mockMvc.perform(put("/api/v1/products/88").header(HttpHeaders.AUTHORIZATION, adminAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUCT_BODY))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/products/88/status").header(HttpHeaders.AUTHORIZATION, adminAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":0}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/products/88").header(HttpHeaders.AUTHORIZATION, adminAuthorization))
                .andExpect(status().isOk());

        verify(operationLogMapper, times(7)).insert(any(SysOperationLog.class));
    }

    @Test
    void shouldReturnFieldErrorsForInvalidProduct() throws Exception {
        mockMvc.perform(post("/api/v1/products").header(HttpHeaders.AUTHORIZATION, adminAuthorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"\",\"categoryId\":1,\"name\":\"\",\"basePrice\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.data.code").value("商品编码不能为空"))
                .andExpect(jsonPath("$.data.basePrice").value("基础价不能小于 0"));
        verify(productService, never()).create(any());
    }

    private String authorization(Long userId, String username, String role) {
        return "Bearer " + jwtUtil.generate(userId, username, role);
    }
}
