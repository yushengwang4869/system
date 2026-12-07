package com.smartquote.module.approval.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.common.result.PageResult;
import com.smartquote.module.approval.entity.ApprovalFlow;
import com.smartquote.module.approval.entity.ApprovalTask;
import com.smartquote.module.approval.entity.DiscountPolicy;
import com.smartquote.module.approval.mapper.ApprovalFlowMapper;
import com.smartquote.module.approval.mapper.ApprovalTaskMapper;
import com.smartquote.module.approval.mapper.DiscountPolicyMapper;
import com.smartquote.module.approval.mq.ApprovalMessagePublisher;
import com.smartquote.module.approval.vo.ApprovalFlowDetailVO;
import com.smartquote.module.approval.vo.ApprovalFlowTaskVO;
import com.smartquote.module.approval.vo.ApprovalFlowVO;
import com.smartquote.module.approval.vo.ApprovalTaskVO;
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
import com.smartquote.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 折扣审批：提交审批、审批链生成、待办/已办、通过/驳回与审批流详情。
 */
@Service
@RequiredArgsConstructor
public class ApprovalService {

    private static final long MAX_PAGE_SIZE = 100;
    private static final BigDecimal DEFAULT_SELF_RATE = new BigDecimal("0.950");
    private static final BigDecimal DEFAULT_SECOND_RATE = new BigDecimal("0.800");
    private static final String DEFAULT_FIRST_ROLE = "MANAGER";
    private static final String DEFAULT_SECOND_ROLE = "ADMIN";
    private static final Set<String> SUBMITTABLE = Set.of("DRAFT", "REJECTED", "TIMEOUT");
    private static final Set<String> OWN_ONLY_ROLES = Set.of("SALES", "CUSTOMER");
    private static final Set<String> GLOBAL_VIEW_ROLES = Set.of("MANAGER", "ADMIN");

    private final QuotationMapper quotationMapper;
    private final QuotationItemMapper quotationItemMapper;
    private final CustomerMapper customerMapper;
    private final SysUserMapper sysUserMapper;
    private final DiscountPolicyMapper discountPolicyMapper;
    private final ApprovalFlowMapper approvalFlowMapper;
    private final ApprovalTaskMapper approvalTaskMapper;
    private final QuotationVersionService versionService;
    private final NotificationService notificationService;
    private final ApprovalMessagePublisher messagePublisher;

    @Value("${smartquote.approval.timeout-delay:PT48H}")
    private Duration timeoutDelay = Duration.ofHours(48);

    /**
     * 提交审批：折扣达自主阈值直接通过；否则按策略生成一级/二级审批链。
     */
    @Transactional
    public ApprovalFlowVO submitApproval(Long quotationId, String comment) {
        Quotation quotation = requireAccessibleQuotation(quotationId);
        if (!SUBMITTABLE.contains(quotation.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "当前报价状态不允许提交审批");
        }
        Long applicantId = currentUserId();
        String applicantRole = UserContext.currentRole();
        List<QuotationItem> items = listItems(quotationId);
        Customer customer = customerMapper.selectById(quotation.getCustomerId());
        LocalDateTime now = LocalDateTime.now();

        String summary = StringUtils.hasText(comment) ? comment.trim() : "提交审批";
        versionService.snapshot(quotation, items, customer, "SUBMIT", summary);

        DiscountPolicy policy = loadPolicy(applicantRole);
        BigDecimal discount = quotation.getDiscountRate() == null ? BigDecimal.ONE : quotation.getDiscountRate();
        if (discount.compareTo(policy.getSelfApproveRate()) >= 0) {
            quotation.setStatus("APPROVED");
            quotation.setSubmittedAt(now);
            quotation.setApprovedAt(now);
            quotation.setLockedAt(now);
            quotation.setUpdatedAt(now);
            quotationMapper.updateById(quotation);
            versionService.snapshot(quotation, items, customer, "APPROVE", "折扣在自主范围内，自动通过");
            return autoApprovedFlow();
        }

        List<ApproverStep> steps = buildSteps(policy, discount, applicantId);
        ApprovalFlow flow = new ApprovalFlow();
        flow.setBizType("QUOTATION");
        flow.setBizId(quotationId);
        flow.setApplicantId(applicantId);
        flow.setStatus("PENDING");
        flow.setCurrentStep(1);
        flow.setTotalSteps(steps.size());
        flow.setCreatedAt(now);
        flow.setUpdatedAt(now);
        approvalFlowMapper.insert(flow);

        List<ApprovalTask> tasks = new ArrayList<>(steps.size());
        for (int index = 0; index < steps.size(); index++) {
            ApproverStep step = steps.get(index);
            ApprovalTask task = new ApprovalTask();
            task.setFlowId(flow.getId());
            task.setStepNo(index + 1);
            task.setApproverRole(step.role());
            task.setApproverId(step.approverId());
            task.setAction("PENDING");
            task.setCreatedAt(now);
            if (index == 0) {
                task.setDeadline(now.plus(timeoutDelay));
            }
            approvalTaskMapper.insert(task);
            tasks.add(task);
        }

        quotation.setStatus("PENDING");
        quotation.setSubmittedAt(now);
        quotation.setUpdatedAt(now);
        quotationMapper.updateById(quotation);

        ApprovalTask first = tasks.get(0);
        notifyTodo(first, quotation);
        messagePublisher.publishRemind(first.getId(), flow.getId(), first.getDeadline());
        messagePublisher.publishTimeout(first.getId(), flow.getId(), first.getDeadline());

        return toFlowVO(flow, tasks);
    }

    public PageResult<ApprovalTaskVO> todoPage(long page, long size) {
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<ApprovalTaskVO> pageRequest = new Page<>(safePage, safeSize);
        approvalTaskMapper.selectTodoPage(pageRequest, currentUserId());
        return new PageResult<>(pageRequest.getRecords(), pageRequest.getTotal(), safePage, safeSize);
    }

    public PageResult<ApprovalTaskVO> donePage(long page, long size) {
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<ApprovalTaskVO> pageRequest = new Page<>(safePage, safeSize);
        approvalTaskMapper.selectDonePage(pageRequest, currentUserId());
        return new PageResult<>(pageRequest.getRecords(), pageRequest.getTotal(), safePage, safeSize);
    }

    /**
     * 审批通过：末级通过后报价锁定并生成 APPROVE 快照；非末级推进到下一审批人。
     */
    @Transactional
    public void approve(Long taskId, String comment) {
        ApprovalTask task = requirePendingTask(taskId);
        ApprovalFlow flow = approvalFlowMapper.selectById(task.getFlowId());
        requireActiveStep(task, flow);
        LocalDateTime now = LocalDateTime.now();

        task.setAction("APPROVED");
        task.setComment(trimToNull(comment));
        task.setActedAt(now);
        approvalTaskMapper.updateById(task);

        Quotation quotation = requireQuotation(flow.getBizId());
        if (task.getStepNo() >= flow.getTotalSteps()) {
            flow.setStatus("APPROVED");
            flow.setUpdatedAt(now);
            approvalFlowMapper.updateById(flow);

            quotation.setStatus("APPROVED");
            quotation.setApprovedAt(now);
            quotation.setLockedAt(now);
            quotation.setUpdatedAt(now);
            quotationMapper.updateById(quotation);

            List<QuotationItem> items = listItems(quotation.getId());
            Customer customer = customerMapper.selectById(quotation.getCustomerId());
            versionService.snapshot(quotation, items, customer, "APPROVE", "审批通过");
            notificationService.create(flow.getApplicantId(), "审批已通过",
                    "报价 " + quotation.getQuoteNo() + " 审批通过，价格已锁定。",
                    "APPROVAL_RESULT", "QUOTATION", quotation.getId());
            return;
        }

        int nextStep = flow.getCurrentStep() + 1;
        flow.setCurrentStep(nextStep);
        flow.setUpdatedAt(now);
        approvalFlowMapper.updateById(flow);

        ApprovalTask next = approvalTaskMapper.selectOne(Wrappers.<ApprovalTask>lambdaQuery()
                .eq(ApprovalTask::getFlowId, flow.getId())
                .eq(ApprovalTask::getStepNo, nextStep));
        if (next == null) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "审批流程缺少下一步审批人");
        }
        next.setDeadline(now.plus(timeoutDelay));
        approvalTaskMapper.updateById(next);
        notifyTodo(next, quotation);
        messagePublisher.publishRemind(next.getId(), flow.getId(), next.getDeadline());
        messagePublisher.publishTimeout(next.getId(), flow.getId(), next.getDeadline());
    }

    /**
     * 驳回：意见必填且不少于 5 个字，报价回 REJECTED。
     */
    @Transactional
    public void reject(Long taskId, String comment) {
        String opinion = comment == null ? "" : comment.trim();
        if (opinion.length() < 5) {
            throw new BizException(ErrorCode.PARAM_INVALID, "驳回意见至少 5 个字");
        }
        ApprovalTask task = requirePendingTask(taskId);
        ApprovalFlow flow = approvalFlowMapper.selectById(task.getFlowId());
        requireActiveStep(task, flow);
        LocalDateTime now = LocalDateTime.now();

        task.setAction("REJECTED");
        task.setComment(opinion);
        task.setActedAt(now);
        approvalTaskMapper.updateById(task);

        flow.setStatus("REJECTED");
        flow.setUpdatedAt(now);
        approvalFlowMapper.updateById(flow);

        Quotation quotation = requireQuotation(flow.getBizId());
        quotation.setStatus("REJECTED");
        quotation.setUpdatedAt(now);
        quotationMapper.updateById(quotation);

        notificationService.create(flow.getApplicantId(), "审批被驳回",
                "报价 " + quotation.getQuoteNo() + " 被驳回：" + opinion,
                "APPROVAL_RESULT", "QUOTATION", quotation.getId());
    }

    public ApprovalFlowDetailVO flowDetail(Long flowId) {
        ApprovalFlow flow = approvalFlowMapper.selectById(flowId);
        if (flow == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "审批流不存在: " + flowId);
        }
        List<ApprovalTask> tasks = approvalTaskMapper.selectList(Wrappers.<ApprovalTask>lambdaQuery()
                .eq(ApprovalTask::getFlowId, flowId)
                .orderByAsc(ApprovalTask::getStepNo));
        Long userId = currentUserId();
        String role = UserContext.currentRole();
        boolean involved = flow.getApplicantId().equals(userId)
                || tasks.stream().anyMatch(task -> task.getApproverId().equals(userId));
        if (!involved && !GLOBAL_VIEW_ROLES.contains(role)) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权查看该审批流");
        }

        Quotation quotation = requireQuotation(flow.getBizId());
        ApprovalFlowDetailVO vo = new ApprovalFlowDetailVO();
        vo.setFlowId(flow.getId());
        vo.setStatus(flow.getStatus());
        vo.setTotalSteps(flow.getTotalSteps());
        vo.setCurrentStep(flow.getCurrentStep());
        vo.setQuotationId(quotation.getId());
        vo.setQuoteNo(quotation.getQuoteNo());
        vo.setTitle(quotation.getTitle());
        vo.setDiscountRate(quotation.getDiscountRate());
        vo.setFinalAmount(quotation.getFinalAmount());
        Customer customer = customerMapper.selectById(quotation.getCustomerId());
        vo.setCustomerName(customer == null ? null : customer.getName());
        SysUser applicant = sysUserMapper.selectById(flow.getApplicantId());
        vo.setApplicantName(applicant == null ? null : applicant.getName());

        Map<Long, String> names = userNames(tasks);
        vo.setTasks(tasks.stream().map(task -> toFlowTask(task, names.get(task.getApproverId()))).toList());
        return vo;
    }

    private ApprovalTask requirePendingTask(Long taskId) {
        ApprovalTask task = approvalTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "审批任务不存在: " + taskId);
        }
        if (!currentUserId().equals(task.getApproverId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权处理该审批任务");
        }
        if (!"PENDING".equals(task.getAction())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "审批任务已处理");
        }
        return task;
    }

    private void requireActiveStep(ApprovalTask task, ApprovalFlow flow) {
        if (flow == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "审批流不存在");
        }
        if (!"PENDING".equals(flow.getStatus())
                || !flow.getCurrentStep().equals(task.getStepNo())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "审批任务已失效，请刷新后重试");
        }
    }

    private List<ApproverStep> buildSteps(DiscountPolicy policy, BigDecimal discount, Long applicantId) {
        List<ApproverStep> steps = new ArrayList<>();
        addStep(steps, policy.getFirstApproverRole(), applicantId);
        if (discount.compareTo(policy.getSecondThresholdRate()) < 0) {
            addStep(steps, policy.getSecondApproverRole(), applicantId);
        }
        if (steps.isEmpty()) {
            SysUser fallback = resolveApprover("ADMIN", applicantId);
            if (fallback != null) {
                steps.add(new ApproverStep("ADMIN", fallback.getId()));
                return steps;
            }
            if (!activeUsers("ADMIN").isEmpty()) {
                throw new BizException(ErrorCode.STATE_CONFLICT, "禁止自审：申请人不能审批自己的报价");
            }
            throw new BizException(ErrorCode.STATE_CONFLICT, "无可用审批人，无法提交审批");
        }
        return steps;
    }

    private void addStep(List<ApproverStep> steps, String role, Long applicantId) {
        if (!StringUtils.hasText(role)) {
            return;
        }
        SysUser approver = resolveApprover(role.trim().toUpperCase(), applicantId);
        if (approver != null) {
            steps.add(new ApproverStep(approver.getRoleCode(), approver.getId()));
        }
    }

    /**
     * 同角色优先选择非申请人；若只有申请人本人则返回 null，表示跳过该节点。
     */
    private SysUser resolveApprover(String role, Long applicantId) {
        return activeUsers(role).stream()
                .filter(user -> !user.getId().equals(applicantId))
                .findFirst()
                .orElse(null);
    }

    private List<SysUser> activeUsers(String role) {
        return sysUserMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getRoleCode, role)
                .eq(SysUser::getStatus, 1)
                .orderByAsc(SysUser::getId));
    }

    private DiscountPolicy loadPolicy(String roleCode) {
        DiscountPolicy policy = null;
        if (StringUtils.hasText(roleCode)) {
            policy = discountPolicyMapper.selectOne(Wrappers.<DiscountPolicy>lambdaQuery()
                    .eq(DiscountPolicy::getRoleCode, roleCode)
                    .eq(DiscountPolicy::getStatus, 1)
                    .last("LIMIT 1"));
        }
        if (policy != null) {
            return policy;
        }
        DiscountPolicy fallback = new DiscountPolicy();
        fallback.setRoleCode(roleCode);
        fallback.setSelfApproveRate(DEFAULT_SELF_RATE);
        fallback.setFirstApproverRole(DEFAULT_FIRST_ROLE);
        fallback.setSecondThresholdRate(DEFAULT_SECOND_RATE);
        fallback.setSecondApproverRole(DEFAULT_SECOND_ROLE);
        fallback.setStatus(1);
        return fallback;
    }

    private Quotation requireAccessibleQuotation(Long quotationId) {
        Quotation quotation = requireQuotation(quotationId);
        String role = UserContext.currentRole();
        if (OWN_ONLY_ROLES.contains(role) && !quotation.getOwnerId().equals(currentUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作该报价: " + quotation.getQuoteNo());
        }
        return quotation;
    }

    private Quotation requireQuotation(Long quotationId) {
        Quotation quotation = quotationMapper.selectById(quotationId);
        if (quotation == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "报价不存在: " + quotationId);
        }
        return quotation;
    }

    private List<QuotationItem> listItems(Long quotationId) {
        return quotationItemMapper.selectList(Wrappers.<QuotationItem>lambdaQuery()
                .eq(QuotationItem::getQuotationId, quotationId)
                .orderByAsc(QuotationItem::getSort)
                .orderByAsc(QuotationItem::getId));
    }

    private void notifyTodo(ApprovalTask task, Quotation quotation) {
        BigDecimal discount = quotation.getDiscountRate() == null ? BigDecimal.ONE : quotation.getDiscountRate();
        notificationService.create(task.getApproverId(), "待审批提醒",
                "报价 " + quotation.getQuoteNo() + "（折扣 " + discount.toPlainString() + "）待您审批。",
                "APPROVAL_TODO", "QUOTATION", quotation.getId());
    }

    private ApprovalFlowVO autoApprovedFlow() {
        ApprovalFlowVO vo = new ApprovalFlowVO();
        vo.setStatus("APPROVED");
        vo.setTotalSteps(0);
        vo.setCurrentStep(0);
        vo.setTasks(List.of());
        return vo;
    }

    private ApprovalFlowVO toFlowVO(ApprovalFlow flow, List<ApprovalTask> tasks) {
        Map<Long, String> names = userNames(tasks);
        ApprovalFlowVO vo = new ApprovalFlowVO();
        vo.setFlowId(flow.getId());
        vo.setStatus(flow.getStatus());
        vo.setTotalSteps(flow.getTotalSteps());
        vo.setCurrentStep(flow.getCurrentStep());
        vo.setTasks(tasks.stream().map(task -> toFlowTask(task, names.get(task.getApproverId()))).toList());
        return vo;
    }

    private Map<Long, String> userNames(List<ApprovalTask> tasks) {
        Map<Long, String> names = new HashMap<>();
        for (ApprovalTask task : tasks) {
            if (task.getApproverId() == null || names.containsKey(task.getApproverId())) {
                continue;
            }
            SysUser user = sysUserMapper.selectById(task.getApproverId());
            names.put(task.getApproverId(), user == null ? null : user.getName());
        }
        return names;
    }

    private ApprovalFlowTaskVO toFlowTask(ApprovalTask task, String approverName) {
        ApprovalFlowTaskVO vo = new ApprovalFlowTaskVO();
        vo.setId(task.getId());
        vo.setStepNo(task.getStepNo());
        vo.setApproverRole(task.getApproverRole());
        vo.setApproverId(task.getApproverId());
        vo.setApproverName(approverName);
        vo.setAction(task.getAction());
        vo.setComment(task.getComment());
        vo.setDeadline(task.getDeadline());
        vo.setActedAt(task.getActedAt());
        vo.setCreatedAt(task.getCreatedAt());
        return vo;
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private Long currentUserId() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }

    private record ApproverStep(String role, Long approverId) {
    }
}
