package com.smartquote.module.product.controller;

import com.smartquote.module.product.service.ProductImportService;
import com.smartquote.module.product.vo.ImportResultVO;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 商品导入与模板下载的权限集成测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class ProductImportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private ProductImportService productImportService;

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
        adminAuthorization = "Bearer " + jwtUtil.generate(1L, "admin", "ADMIN");
        viewerAuthorization = "Bearer " + jwtUtil.generate(2L, "demo", "VIEWER");
        when(permissionMapper.selectCodesByRole(anyString())).thenAnswer(invocation -> {
            String role = invocation.getArgument(0);
            if ("ADMIN".equals(role)) {
                return List.of("product:view", "product:import", "product:export");
            }
            if ("VIEWER".equals(role)) {
                return List.of("product:view");
            }
            return List.of();
        });
    }

    @Test
    void shouldAllowAdminToImport() throws Exception {
        ImportResultVO result = ImportResultVO.success(2);
        when(productImportService.importProducts(any())).thenReturn(result);
        MockMultipartFile file = new MockMultipartFile("file", "products.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[]{1});

        mockMvc.perform(multipart("/api/v1/products/import").file(file)
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.successCount").value(2));
    }

    @Test
    void shouldRejectViewerImportAndTemplate() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "products.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[]{1});

        mockMvc.perform(multipart("/api/v1/products/import").file(file)
                        .header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(get("/api/v1/products/export-template")
                        .header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isForbidden());

        verify(productImportService, never()).importProducts(any());
        verify(productImportService, never()).writeTemplate(any());
    }
}
