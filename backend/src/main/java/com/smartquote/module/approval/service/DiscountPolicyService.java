package com.smartquote.module.approval.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.approval.dto.DiscountPolicySaveReq;
import com.smartquote.module.approval.entity.DiscountPolicy;
import com.smartquote.module.approval.mapper.DiscountPolicyMapper;
import com.smartquote.module.approval.vo.DiscountPolicyVO;
import com.smartquote.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 折扣策略查询与维护。
 */
@Service
@RequiredArgsConstructor
public class DiscountPolicyService {

    private static final BigDecimal MIN_RATE = BigDecimal.ZERO;
    private static final BigDecimal MAX_RATE = BigDecimal.ONE;

    private final DiscountPolicyMapper discountPolicyMapper;

    public List<DiscountPolicyVO> list() {
        return discountPolicyMapper.selectList(Wrappers.<DiscountPolicy>lambdaQuery()
                        .orderByAsc(DiscountPolicy::getId))
                .stream().map(this::toVO).toList();
    }

    @Transactional
    public void update(Long id, DiscountPolicySaveReq request) {
        DiscountPolicy policy = discountPolicyMapper.selectById(id);
        if (policy == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "折扣策略不存在: " + id);
        }
        BigDecimal selfRate = requireRate(request.getSelfApproveRate(), "自主折扣下限");
        BigDecimal secondRate = requireRate(request.getSecondThresholdRate(), "二级审批触发下限");
        if (secondRate.compareTo(selfRate) > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "二级审批触发下限不能高于自主折扣下限");
        }
        String firstRole = requireRole(request.getFirstApproverRole(), "一级审批角色");
        String secondRole = requireRole(request.getSecondApproverRole(), "二级审批角色");
        Integer status = request.getStatus();
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "策略状态仅支持 0 或 1");
        }
        String roleCode = request.getRoleCode() == null ? policy.getRoleCode() : request.getRoleCode().trim();
        if (!roleCode.equals(policy.getRoleCode())) {
            Long exists = discountPolicyMapper.selectCount(Wrappers.<DiscountPolicy>lambdaQuery()
                    .eq(DiscountPolicy::getRoleCode, roleCode));
            if (exists != null && exists > 0) {
                throw new BizException(ErrorCode.DUPLICATE, "该角色已存在折扣策略");
            }
        }
        policy.setRoleCode(roleCode);
        policy.setSelfApproveRate(selfRate);
        policy.setFirstApproverRole(firstRole);
        policy.setSecondThresholdRate(secondRate);
        policy.setSecondApproverRole(secondRole);
        policy.setStatus(status);
        policy.setUpdatedBy(UserContext.currentUserId());
        policy.setUpdatedAt(LocalDateTime.now());
        discountPolicyMapper.updateById(policy);
    }

    private BigDecimal requireRate(BigDecimal value, String field) {
        if (value == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, field + "不能为空");
        }
        if (value.compareTo(MIN_RATE) < 0 || value.compareTo(MAX_RATE) > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, field + "需在 0 到 1 之间");
        }
        return value;
    }

    private String requireRole(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new BizException(ErrorCode.PARAM_INVALID, field + "不能为空");
        }
        return value.trim().toUpperCase();
    }

    private DiscountPolicyVO toVO(DiscountPolicy policy) {
        DiscountPolicyVO vo = new DiscountPolicyVO();
        vo.setId(policy.getId());
        vo.setRoleCode(policy.getRoleCode());
        vo.setSelfApproveRate(policy.getSelfApproveRate());
        vo.setFirstApproverRole(policy.getFirstApproverRole());
        vo.setSecondThresholdRate(policy.getSecondThresholdRate());
        vo.setSecondApproverRole(policy.getSecondApproverRole());
        vo.setStatus(policy.getStatus());
        vo.setUpdatedAt(policy.getUpdatedAt());
        return vo;
    }
}
