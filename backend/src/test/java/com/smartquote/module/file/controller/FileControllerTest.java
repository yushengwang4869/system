package com.smartquote.module.file.controller;

import com.smartquote.module.file.service.FileService;
import com.smartquote.module.file.vo.FileVO;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 文件上传接口权限与参数集成测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class FileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private FileService fileService;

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
                return List.of("product:view", "product:update");
            }
            if ("VIEWER".equals(role)) {
                return List.of("product:view");
            }
            return List.of();
        });
    }

    @Test
    void shouldAllowAdminToUpload() throws Exception {
        FileVO vo = new FileVO();
        vo.setFileId("product-image/202612/abc.png");
        vo.setUrl("http://127.0.0.1:9000/smartquote/product-image/202612/abc.png");
        when(fileService.upload(any(), any())).thenReturn(vo);
        MockMultipartFile file = new MockMultipartFile("file", "logo.png", "image/png", new byte[]{1});

        mockMvc.perform(multipart("/api/v1/files/upload").file(file)
                        .param("bizType", "PRODUCT_IMAGE")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.url").value(vo.getUrl()));
    }

    @Test
    void shouldRejectViewerUpload() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "logo.png", "image/png", new byte[]{1});

        mockMvc.perform(multipart("/api/v1/files/upload").file(file)
                        .header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
        verify(fileService, never()).upload(any(), any());
    }
}
