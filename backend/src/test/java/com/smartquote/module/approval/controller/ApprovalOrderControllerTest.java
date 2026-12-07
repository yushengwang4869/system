package com.smartquote.module.approval.controller;

import com.smartquote.common.result.PageResult;
import com.smartquote.module.approval.service.ApprovalService;
import com.smartquote.module.approval.service.DiscountPolicyService;
import com.smartquote.module.approval.vo.ApprovalFlowDetailVO;
import com.smartquote.module.approval.vo.ApprovalFlowVO;
import com.smartquote.module.approval.vo.ApprovalTaskVO;
import com.smartquote.module.approval.vo.DiscountPolicyVO;
import com.smartquote.module.notification.service.NotificationService;
import com.smartquote.module.notification.vo.NotificationPageVO;
import com.smartquote.module.order.service.OrderExportService;
import com.smartquote.module.order.service.OrderService;
import com.smartquote.module.order.vo.OrderDetailVO;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 审批、通知与订单接口的权限与路由集成测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApprovalOrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private ApprovalService approvalService;
    @MockitoBean
    private DiscountPolicyService discountPolicyService;
    @MockitoBean
    private NotificationService notificationService;
    @MockitoBean
    private OrderService orderService;
    @MockitoBean
    private OrderExportService orderExportService;
    @MockitoBean
    private SysPermissionMapper permissionMapper;
    @MockitoBean
    private SysOperationLogMapper operationLogMapper;
    @MockitoBean
    private StringRedisTemplate stringRedisTemplate;

    private String managerAuthorization;
    private String salesAuthorization;
    private String viewerAuthorization;

    @BeforeEach
    void setUp() {
        managerAuthorization = "Bearer " + jwtUtil.generate(7L, "manager", "MANAGER");
        salesAuthorization = "Bearer " + jwtUtil.generate(5L, "sales", "SALES");
        viewerAuthorization = "Bearer " + jwtUtil.generate(2L, "demo", "VIEWER");
        when(permissionMapper.selectCodesByRole(anyString())).thenAnswer(invocation ->
                switch ((String) invocation.getArgument(0)) {
            case "MANAGER" -> List.of("approval:view", "approval:approve", "approval:reject", "approval:policy",
                    "quotation:submit", "quotation:convert", "order:view", "order:update", "order:export");
            case "SALES" -> List.of("quotation:submit", "quotation:convert", "order:view", "order:export");
            case "VIEWER" -> List.of("quotation:view", "order:view", "product:view", "customer:view");
            default -> List.of();
        });
    }

    @Test
    void shouldExposeApprovalTodoDoneAndFlowDetail() throws Exception {
        when(approvalService.todoPage(1, 10))
                .thenReturn(new PageResult<>(List.of(new ApprovalTaskVO()), 1, 1, 10));
        when(approvalService.donePage(1, 10))
                .thenReturn(new PageResult<>(List.of(), 0, 1, 10));
        when(approvalService.flowDetail(12L)).thenReturn(new ApprovalFlowDetailVO());

        mockMvc.perform(get("/api/v1/approvals/todo").header(HttpHeaders.AUTHORIZATION, managerAuthorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1));
        mockMvc.perform(get("/api/v1/approvals/done").header(HttpHeaders.AUTHORIZATION, managerAuthorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/api/v1/approvals/flows/12").header(HttpHeaders.AUTHORIZATION, managerAuthorization))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/approvals/todo").header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void shouldApproveAndRejectWithPermission() throws Exception {
        mockMvc.perform(post("/api/v1/approvals/31/approve").header(HttpHeaders.AUTHORIZATION, managerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"同意\"}"))
                .andExpect(status().isOk());
        verify(approvalService).approve(31L, "同意");

        mockMvc.perform(post("/api/v1/approvals/31/reject").header(HttpHeaders.AUTHORIZATION, managerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"折扣过低，请调整\"}"))
                .andExpect(status().isOk());
        verify(approvalService).reject(31L, "折扣过低，请调整");

        mockMvc.perform(post("/api/v1/approvals/31/approve").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldManageDiscountPolicyOnlyWithPolicyPermission() throws Exception {
        when(discountPolicyService.list()).thenReturn(List.of(new DiscountPolicyVO()));

        mockMvc.perform(get("/api/v1/discount-policies").header(HttpHeaders.AUTHORIZATION, managerAuthorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isArray());
        mockMvc.perform(put("/api/v1/discount-policies/1").header(HttpHeaders.AUTHORIZATION, managerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleCode\":\"SALES\",\"selfApproveRate\":0.95,"
                                + "\"firstApproverRole\":\"MANAGER\",\"secondThresholdRate\":0.8,"
                                + "\"secondApproverRole\":\"ADMIN\",\"status\":1}"))
                .andExpect(status().isOk());
        verify(discountPolicyService).update(eq(1L), any());

        mockMvc.perform(get("/api/v1/discount-policies").header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldSubmitApprovalAndConvertOrderFromQuotation() throws Exception {
        when(approvalService.submitApproval(20L, "提交")).thenReturn(new ApprovalFlowVO());
        when(orderService.convert(20L, "请尽快发货")).thenReturn(new OrderDetailVO());

        mockMvc.perform(post("/api/v1/quotations/20/submit-approval")
                        .header(HttpHeaders.AUTHORIZATION, salesAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"提交\"}"))
                .andExpect(status().isOk());
        verify(approvalService).submitApproval(20L, "提交");

        mockMvc.perform(post("/api/v1/quotations/20/convert-order")
                        .header(HttpHeaders.AUTHORIZATION, salesAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"remark\":\"请尽快发货\"}"))
                .andExpect(status().isOk());
        verify(orderService).convert(20L, "请尽快发货");

        mockMvc.perform(post("/api/v1/quotations/20/submit-approval")
                        .header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldQueryOrdersAndGuardStatusUpdates() throws Exception {
        when(orderService.page(any(), any(), any(), any(), eq(1L), eq(10L)))
                .thenReturn(new PageResult<>(List.of(), 0, 1, 10));
        when(orderService.detail(1L)).thenReturn(new OrderDetailVO());

        mockMvc.perform(get("/api/v1/orders").header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/api/v1/orders/1").header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/orders/1/status").header(HttpHeaders.AUTHORIZATION, viewerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"toStatus\":\"CONFIRMED\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/orders/1/status").header(HttpHeaders.AUTHORIZATION, salesAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"toStatus\":\"CONFIRMED\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/orders/1/status").header(HttpHeaders.AUTHORIZATION, managerAuthorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"toStatus\":\"CONFIRMED\"}"))
                .andExpect(status().isOk());
        verify(orderService).updateStatus(1L, "CONFIRMED", null);
    }

    @Test
    void shouldExportOrderAndListNotifications() throws Exception {
        when(orderService.detail(1L)).thenReturn(new OrderDetailVO());
        when(orderExportService.respond(any())).thenReturn(ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''demo.xlsx")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new byte[]{1, 2}));
        when(notificationService.page(null, 1, 10))
                .thenReturn(new NotificationPageVO(List.of(), 0, 1, 10, 2));

        mockMvc.perform(get("/api/v1/orders/1/export").header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/notifications").header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.unreadCount").value(2));
    }
}
