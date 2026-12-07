package com.smartquote.module.approval.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.approval.entity.ApprovalFlow;
import com.smartquote.module.approval.entity.ApprovalTask;
import com.smartquote.module.approval.entity.DiscountPolicy;
import com.smartquote.module.approval.mapper.ApprovalFlowMapper;
import com.smartquote.module.approval.mapper.ApprovalTaskMapper;
import com.smartquote.module.approval.mapper.DiscountPolicyMapper;
import com.smartquote.module.approval.mq.ApprovalMessagePublisher;
import com.smartquote.module.approval.vo.ApprovalFlowVO;
import com.smartquote.module.customer.entity.Customer;
import com.smartquote.module.customer.mapper.CustomerMapper;
import com.smartquote.module.notification.service.NotificationService;
import com.smartquote.module.quotation.entity.Quotation;
import com.smartquote.module.quotation.entity.QuotationItem;
import com.smartquote.module.quotation.mapper.QuotationItemMapper;
import com.smartquote.module.quotation.mapper.QuotationMapper;
import com.smartquote.module.quotation.service.QuotationVersionService;
import com.smartquote.module.system.entity.SysUser;
import com.smartquote.module.system.mapper.SysUserMapper;
import com.smartquote.security.JwtUtil;
import com.smartquote.security.UserContext;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApprovalServiceTest {

    @Mock
    private QuotationMapper quotationMapper;
    @Mock
    private QuotationItemMapper quotationItemMapper;
    @Mock
    private CustomerMapper customerMapper;
    @Mock
    private SysUserMapper sysUserMapper;
    @Mock
    private DiscountPolicyMapper discountPolicyMapper;
    @Mock
    private ApprovalFlowMapper approvalFlowMapper;
    @Mock
    private ApprovalTaskMapper approvalTaskMapper;
    @Mock
    private QuotationVersionService versionService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private ApprovalMessagePublisher messagePublisher;

    private ApprovalService approvalService;

    @BeforeEach
    void setUp() {
        initTable(QuotationItem.class);
        initTable(SysUser.class);
        initTable(DiscountPolicy.class);
        initTable(ApprovalTask.class);
        initTable(ApprovalFlow.class);
        approvalService = new ApprovalService(quotationMapper, quotationItemMapper, customerMapper, sysUserMapper,
                discountPolicyMapper, approvalFlowMapper, approvalTaskMapper, versionService,
                notificationService, messagePublisher);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void shouldAutoApproveWhenDiscountReachesSelfThreshold() {
        loginAs(5L, "SALES");
        Quotation quotation = quotation(20L, 5L, "DRAFT", "0.950");
        when(quotationMapper.selectById(20L)).thenReturn(quotation);
        when(customerMapper.selectById(9L)).thenReturn(customer());
        when(discountPolicyMapper.selectOne(any())).thenReturn(policy("SALES", "0.950", "MANAGER", "0.800", "ADMIN"));

        ApprovalFlowVO result = approvalService.submitApproval(20L, "提交");

        assertThat(result.getStatus()).isEqualTo("APPROVED");
        assertThat(result.getTotalSteps()).isZero();
        assertThat(quotation.getStatus()).isEqualTo("APPROVED");
        assertThat(quotation.getLockedAt()).isNotNull();
        assertThat(quotation.getApprovedAt()).isNotNull();
        verify(versionService, times(2)).snapshot(eq(quotation), anyList(), any(), anyString(), anyString());
        verify(approvalFlowMapper, never()).insert(any(ApprovalFlow.class));
        verify(messagePublisher, never()).publishRemind(anyLong(), anyLong(), any());
    }

    @Test
    void shouldBuildTwoLevelApprovalChainBelowSecondThreshold() {
        loginAs(5L, "SALES");
        Quotation quotation = quotation(20L, 5L, "DRAFT", "0.750");
        when(quotationMapper.selectById(20L)).thenReturn(quotation);
        when(customerMapper.selectById(9L)).thenReturn(customer());
        when(discountPolicyMapper.selectOne(any())).thenReturn(policy("SALES", "0.950", "MANAGER", "0.800", "ADMIN"));
        when(sysUserMapper.selectList(any())).thenReturn(List.of(user(7L, "MANAGER")), List.of(user(8L, "ADMIN")));
        stubFlowAndTaskIds();

        ApprovalFlowVO result = approvalService.submitApproval(20L, null);

        assertThat(quotation.getStatus()).isEqualTo("PENDING");
        assertThat(result.getTotalSteps()).isEqualTo(2);
        assertThat(result.getTasks()).hasSize(2);
        ArgumentCaptor<ApprovalTask> captor = ArgumentCaptor.forClass(ApprovalTask.class);
        verify(approvalTaskMapper, times(2)).insert(captor.capture());
        List<ApprovalTask> tasks = captor.getAllValues();
        assertThat(tasks.get(0).getStepNo()).isEqualTo(1);
        assertThat(tasks.get(0).getApproverId()).isEqualTo(7L);
        assertThat(tasks.get(0).getApproverRole()).isEqualTo("MANAGER");
        assertThat(tasks.get(0).getDeadline()).isNotNull();
        assertThat(tasks.get(1).getStepNo()).isEqualTo(2);
        assertThat(tasks.get(1).getApproverId()).isEqualTo(8L);
        assertThat(tasks.get(1).getDeadline()).isNull();
        verify(notificationService).create(eq(7L), eq("待审批提醒"), contains("Q20261204000001"),
                eq("APPROVAL_TODO"), eq("QUOTATION"), eq(20L));
        verify(messagePublisher).publishRemind(eq(101L), eq(50L), any(LocalDateTime.class));
        verify(messagePublisher).publishTimeout(eq(101L), eq(50L), any(LocalDateTime.class));
    }

    @Test
    void shouldSkipApplicantAndFallbackToAdmin() {
        loginAs(7L, "MANAGER");
        Quotation quotation = quotation(20L, 7L, "DRAFT", "0.820");
        when(quotationMapper.selectById(20L)).thenReturn(quotation);
        when(customerMapper.selectById(9L)).thenReturn(customer());
        when(discountPolicyMapper.selectOne(any())).thenReturn(policy("MANAGER", "0.850", "MANAGER", "0.800", "ADMIN"));
        when(sysUserMapper.selectList(any())).thenReturn(List.of(user(7L, "MANAGER")),
                List.of(user(8L, "ADMIN")), List.of(user(8L, "ADMIN")));
        stubFlowAndTaskIds();

        ApprovalFlowVO result = approvalService.submitApproval(20L, null);

        assertThat(result.getTotalSteps()).isEqualTo(1);
        assertThat(result.getTasks()).singleElement()
                .satisfies(task -> {
                    assertThat(task.getApproverId()).isEqualTo(8L);
                    assertThat(task.getApproverRole()).isEqualTo("ADMIN");
                });
    }

    @Test
    void shouldRejectSelfApprovalWhenOnlyApplicantIsAdmin() {
        loginAs(1L, "ADMIN");
        Quotation quotation = quotation(20L, 1L, "DRAFT", "0.900");
        when(quotationMapper.selectById(20L)).thenReturn(quotation);
        when(customerMapper.selectById(9L)).thenReturn(customer());
        when(sysUserMapper.selectList(any())).thenReturn(List.of(), List.of(user(1L, "ADMIN")),
                List.of(user(1L, "ADMIN")));

        assertThatThrownBy(() -> approvalService.submitApproval(20L, null))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                    assertThat(ex.getMessage()).contains("禁止自审");
                });
        verify(approvalFlowMapper, never()).insert(any(ApprovalFlow.class));
    }

    @Test
    void shouldApproveLastStepAndLockQuotation() {
        loginAs(7L, "MANAGER");
        ApprovalTask task = task(101L, 50L, 1, 7L);
        ApprovalFlow flow = flow(50L, 1, 1);
        Quotation quotation = quotation(20L, 5L, "PENDING", "0.900");
        when(approvalTaskMapper.selectById(101L)).thenReturn(task);
        when(approvalFlowMapper.selectById(50L)).thenReturn(flow);
        when(quotationMapper.selectById(20L)).thenReturn(quotation);
        when(quotationItemMapper.selectList(any())).thenReturn(List.of());
        when(customerMapper.selectById(9L)).thenReturn(customer());

        approvalService.approve(101L, "同意");

        assertThat(task.getAction()).isEqualTo("APPROVED");
        assertThat(task.getComment()).isEqualTo("同意");
        assertThat(flow.getStatus()).isEqualTo("APPROVED");
        assertThat(quotation.getStatus()).isEqualTo("APPROVED");
        assertThat(quotation.getLockedAt()).isNotNull();
        verify(versionService).snapshot(eq(quotation), anyList(), any(), eq("APPROVE"), anyString());
        verify(notificationService).create(eq(5L), eq("审批已通过"), contains("Q20261204000001"),
                eq("APPROVAL_RESULT"), eq("QUOTATION"), eq(20L));
    }

    @Test
    void shouldAdvanceToNextStepAndNotifyNextApprover() {
        loginAs(7L, "MANAGER");
        ApprovalTask task = task(101L, 50L, 1, 7L);
        ApprovalFlow flow = flow(50L, 2, 1);
        ApprovalTask next = task(102L, 50L, 2, 8L);
        Quotation quotation = quotation(20L, 5L, "PENDING", "0.750");
        when(approvalTaskMapper.selectById(101L)).thenReturn(task);
        when(approvalFlowMapper.selectById(50L)).thenReturn(flow);
        when(quotationMapper.selectById(20L)).thenReturn(quotation);
        when(approvalTaskMapper.selectOne(any())).thenReturn(next);

        approvalService.approve(101L, null);

        assertThat(flow.getCurrentStep()).isEqualTo(2);
        assertThat(next.getDeadline()).isNotNull();
        verify(approvalTaskMapper, times(2)).updateById(any(ApprovalTask.class));
        verify(notificationService).create(eq(8L), eq("待审批提醒"), contains("Q20261204000001"),
                eq("APPROVAL_TODO"), eq("QUOTATION"), eq(20L));
        verify(messagePublisher).publishRemind(eq(102L), eq(50L), any(LocalDateTime.class));
        verify(versionService, never()).snapshot(any(), anyList(), any(), anyString(), anyString());
    }

    @Test
    void shouldRejectRejectWithShortComment() {
        loginAs(7L, "MANAGER");

        assertThatThrownBy(() -> approvalService.reject(101L, "同意"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
        verifyNoInteractions(approvalTaskMapper);
    }

    @Test
    void shouldRejectQuotationAndNotifyApplicant() {
        loginAs(7L, "MANAGER");
        ApprovalTask task = task(101L, 50L, 1, 7L);
        ApprovalFlow flow = flow(50L, 1, 1);
        Quotation quotation = quotation(20L, 5L, "PENDING", "0.750");
        when(approvalTaskMapper.selectById(101L)).thenReturn(task);
        when(approvalFlowMapper.selectById(50L)).thenReturn(flow);
        when(quotationMapper.selectById(20L)).thenReturn(quotation);

        approvalService.reject(101L, "  折扣过低，请调整  ");

        assertThat(task.getAction()).isEqualTo("REJECTED");
        assertThat(task.getComment()).isEqualTo("折扣过低，请调整");
        assertThat(flow.getStatus()).isEqualTo("REJECTED");
        assertThat(quotation.getStatus()).isEqualTo("REJECTED");
        verify(notificationService).create(eq(5L), eq("审批被驳回"), contains("折扣过低，请调整"),
                eq("APPROVAL_RESULT"), eq("QUOTATION"), eq(20L));
    }

    @Test
    void shouldForbidOutsiderViewingFlow() {
        loginAs(9L, "SALES");
        ApprovalFlow flow = flow(50L, 1, 1);
        when(approvalFlowMapper.selectById(50L)).thenReturn(flow);
        when(approvalTaskMapper.selectList(any())).thenReturn(List.of(task(101L, 50L, 1, 7L)));

        assertThatThrownBy(() -> approvalService.flowDetail(50L))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
    }

    private void stubFlowAndTaskIds() {
        AtomicLong taskId = new AtomicLong(100);
        doAnswer(invocation -> {
            ApprovalFlow flow = invocation.getArgument(0);
            flow.setId(50L);
            return 1;
        }).when(approvalFlowMapper).insert(any(ApprovalFlow.class));
        doAnswer(invocation -> {
            ApprovalTask task = invocation.getArgument(0);
            task.setId(taskId.incrementAndGet());
            return 1;
        }).when(approvalTaskMapper).insert(any(ApprovalTask.class));
    }

    private void loginAs(Long userId, String role) {
        UserContext.set(new JwtUtil.JwtPayload(userId, "user" + userId, role, "jti", Instant.now().plusSeconds(60)));
    }

    private void initTable(Class<?> entity) {
        if (TableInfoHelper.getTableInfo(entity) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), entity);
        }
    }

    private Quotation quotation(Long id, Long ownerId, String status, String discount) {
        Quotation quotation = new Quotation();
        quotation.setId(id);
        quotation.setQuoteNo("Q20261204000001");
        quotation.setTitle("某支队体能考核方案");
        quotation.setCustomerId(9L);
        quotation.setOwnerId(ownerId);
        quotation.setStatus(status);
        quotation.setDiscountRate(new BigDecimal(discount));
        quotation.setTaxRate(new BigDecimal("0.130"));
        quotation.setTotalAmount(new BigDecimal("100.00"));
        quotation.setFinalAmount(new BigDecimal("113.00"));
        quotation.setCurrentVersion(1);
        return quotation;
    }

    private Customer customer() {
        Customer customer = new Customer();
        customer.setId(9L);
        customer.setName("某支队");
        customer.setContactName("张三");
        customer.setPhone("13800000000");
        return customer;
    }

    private SysUser user(Long id, String role) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setName("用户" + id);
        user.setRoleCode(role);
        user.setStatus(1);
        return user;
    }

    private DiscountPolicy policy(String role, String self, String first, String secondThreshold, String second) {
        DiscountPolicy policy = new DiscountPolicy();
        policy.setRoleCode(role);
        policy.setSelfApproveRate(new BigDecimal(self));
        policy.setFirstApproverRole(first);
        policy.setSecondThresholdRate(new BigDecimal(secondThreshold));
        policy.setSecondApproverRole(second);
        policy.setStatus(1);
        return policy;
    }

    private ApprovalFlow flow(Long id, int totalSteps, int currentStep) {
        ApprovalFlow flow = new ApprovalFlow();
        flow.setId(id);
        flow.setBizType("QUOTATION");
        flow.setBizId(20L);
        flow.setApplicantId(5L);
        flow.setStatus("PENDING");
        flow.setTotalSteps(totalSteps);
        flow.setCurrentStep(currentStep);
        return flow;
    }

    private ApprovalTask task(Long id, Long flowId, int stepNo, Long approverId) {
        ApprovalTask task = new ApprovalTask();
        task.setId(id);
        task.setFlowId(flowId);
        task.setStepNo(stepNo);
        task.setApproverRole("MANAGER");
        task.setApproverId(approverId);
        task.setAction("PENDING");
        task.setCreatedAt(LocalDateTime.now());
        return task;
    }
}
