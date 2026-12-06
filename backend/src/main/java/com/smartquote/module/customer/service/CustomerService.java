package com.smartquote.module.customer.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.common.result.PageResult;
import com.smartquote.module.customer.dto.CustomerSaveReq;
import com.smartquote.module.customer.dto.FollowUpSaveReq;
import com.smartquote.module.customer.dto.OpportunitySaveReq;
import com.smartquote.module.customer.entity.Customer;
import com.smartquote.module.customer.entity.FollowUp;
import com.smartquote.module.customer.entity.Opportunity;
import com.smartquote.module.customer.mapper.CustomerMapper;
import com.smartquote.module.customer.mapper.FollowUpMapper;
import com.smartquote.module.customer.mapper.OpportunityMapper;
import com.smartquote.module.customer.vo.Customer360VO;
import com.smartquote.module.customer.vo.CustomerLastFollowVO;
import com.smartquote.module.customer.vo.CustomerVO;
import com.smartquote.module.customer.vo.FollowUpVO;
import com.smartquote.module.customer.vo.OpportunityVO;
import com.smartquote.module.system.entity.SysUser;
import com.smartquote.module.system.mapper.SysUserMapper;
import com.smartquote.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 客户 CRUD、去重、数据范围与 360 视图。
 */
@Service
@RequiredArgsConstructor
public class CustomerService {

    private static final long MAX_PAGE_SIZE = 100;
    private static final String DEFAULT_LEVEL = "C";
    private static final Set<String> OWN_ONLY_ROLES = Set.of("SALES", "CUSTOMER");
    private static final Set<String> OPPORTUNITY_STAGES = Set.of(
            "INITIAL", "NEED_CONFIRMED", "QUOTING", "WON", "LOST");
    private static final Set<String> FINAL_STAGES = Set.of("WON", "LOST");

    private final CustomerMapper customerMapper;
    private final FollowUpMapper followUpMapper;
    private final OpportunityMapper opportunityMapper;
    private final SysUserMapper sysUserMapper;

    public PageResult<CustomerVO> page(String keyword, String level, Long ownerId, long page, long size) {
        validateLevel(level);
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Long effectiveOwnerId = ownOnly() ? currentUserId() : ownerId;

        Page<Customer> pageRequest = new Page<>(safePage, safeSize);
        customerMapper.selectPage(pageRequest, Wrappers.<Customer>lambdaQuery()
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(Customer::getName, keyword)
                        .or()
                        .like(Customer::getContactName, keyword)
                        .or()
                        .like(Customer::getPhone, keyword))
                .eq(StringUtils.hasText(level), Customer::getLevel, level)
                .eq(effectiveOwnerId != null, Customer::getOwnerId, effectiveOwnerId)
                .orderByDesc(Customer::getId));

        List<Customer> customers = pageRequest.getRecords();
        Map<Long, String> ownerNames = loadOwnerNames(customers.stream()
                .map(Customer::getOwnerId).distinct().toList());
        Map<Long, CustomerLastFollowVO> lastFollows = loadLastFollows(customers.stream()
                .map(Customer::getId).toList());
        List<CustomerVO> records = customers.stream()
                .map(customer -> toVO(customer, ownerNames.get(customer.getOwnerId()),
                        lastFollows.get(customer.getId())))
                .toList();
        return new PageResult<>(records, pageRequest.getTotal(), safePage, safeSize);
    }

    @Transactional
    public Long create(CustomerSaveReq request) {
        String name = request.getName().trim();
        String phone = request.getPhone().trim();
        ensureUnique(name, phone, null);
        validateLevel(request.getLevel());

        Customer customer = new Customer();
        applyRequest(customer, request, name, phone);
        customer.setOwnerId(resolveOwnerId(request.getOwnerId()));
        try {
            customerMapper.insert(customer);
        } catch (DuplicateKeyException ex) {
            throw duplicate();
        }
        return customer.getId();
    }

    @Transactional
    public void update(Long id, CustomerSaveReq request) {
        Customer customer = requireAccessible(id);
        String name = request.getName().trim();
        String phone = request.getPhone().trim();
        ensureUnique(name, phone, id);
        validateLevel(request.getLevel());

        String oldRemark = customer.getRemark();
        applyRequest(customer, request, name, phone);
        if (request.getRemark() == null) {
            customer.setRemark(oldRemark);
        }
        if ("ADMIN".equals(UserContext.currentRole()) && request.getOwnerId() != null) {
            ensureOwnerExists(request.getOwnerId());
            customer.setOwnerId(request.getOwnerId());
        }
        try {
            customerMapper.updateById(customer);
        } catch (DuplicateKeyException ex) {
            throw duplicate();
        }
    }

    @Transactional
    public void delete(Long id) {
        requireAccessible(id);
        customerMapper.deleteById(id);
    }

    public Customer360VO view360(Long id) {
        Customer customer = requireAccessible(id);
        Customer360VO vo = new Customer360VO();
        List<FollowUpVO> followUps = followUpMapper.selectRecentByCustomer(id);
        Map<Long, String> ownerNames = loadOwnerNames(List.of(customer.getOwnerId()));
        CustomerLastFollowVO lastFollow = new CustomerLastFollowVO();
        if (!followUps.isEmpty()) {
            lastFollow.setLastFollowAt(followUps.get(0).getCreatedAt());
        }
        vo.setCustomer(toVO(customer, ownerNames.get(customer.getOwnerId()), lastFollow));
        vo.setQuotations(customerMapper.selectQuotations(id));
        vo.setOrders(customerMapper.selectOrders(id));
        vo.setFollowUps(followUps);
        vo.setOpportunities(listOpportunities(id));
        BigDecimal dealAmount = customerMapper.selectDealAmount(id);
        vo.setDealAmount(dealAmount == null ? BigDecimal.ZERO : dealAmount);
        return vo;
    }

    public PageResult<FollowUpVO> followUpPage(Long customerId, long page, long size) {
        requireAccessible(customerId);
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<FollowUpVO> pageRequest = new Page<>(safePage, safeSize);
        followUpMapper.selectPageByCustomer(pageRequest, customerId);
        return new PageResult<>(pageRequest.getRecords(), pageRequest.getTotal(), safePage, safeSize);
    }

    @Transactional
    public Long createFollowUp(Long customerId, FollowUpSaveReq request) {
        requireAccessible(customerId);
        FollowUp followUp = new FollowUp();
        followUp.setCustomerId(customerId);
        followUp.setUserId(currentUserId());
        followUp.setType(request.getType());
        followUp.setContent(request.getContent().trim());
        followUp.setNextTime(request.getNextTime());
        followUpMapper.insert(followUp);
        return followUp.getId();
    }

    public PageResult<OpportunityVO> opportunityPage(Long customerId, String stage,
                                                     Long ownerId, long page, long size) {
        validateStage(stage);
        if (customerId != null) {
            requireAccessible(customerId);
        }
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Long effectiveOwnerId = ownOnly() ? currentUserId() : ownerId;
        Page<Opportunity> pageRequest = new Page<>(safePage, safeSize);
        opportunityMapper.selectPage(pageRequest, Wrappers.<Opportunity>lambdaQuery()
                .eq(customerId != null, Opportunity::getCustomerId, customerId)
                .eq(StringUtils.hasText(stage), Opportunity::getStage, stage)
                .eq(effectiveOwnerId != null, Opportunity::getOwnerId, effectiveOwnerId)
                .orderByDesc(Opportunity::getId));
        return new PageResult<>(pageRequest.getRecords().stream().map(this::toVO).toList(),
                pageRequest.getTotal(), safePage, safeSize);
    }

    @Transactional
    public Long createOpportunity(OpportunitySaveReq request) {
        requireAccessible(request.getCustomerId());
        String name = request.getName().trim();
        ensureOpportunityNameUnique(request.getCustomerId(), name, null);

        Opportunity opportunity = new Opportunity();
        opportunity.setCustomerId(request.getCustomerId());
        opportunity.setName(name);
        opportunity.setStage(StringUtils.hasText(request.getStage()) ? request.getStage() : "INITIAL");
        opportunity.setEstimatedAmount(request.getEstimatedAmount());
        opportunity.setExpectedDate(request.getExpectedDate());
        opportunity.setOwnerId(currentUserId());
        opportunity.setRemark(request.getRemark());
        opportunityMapper.insert(opportunity);
        return opportunity.getId();
    }

    @Transactional
    public void updateOpportunity(Long id, OpportunitySaveReq request) {
        Opportunity opportunity = requireOpportunity(id);
        requireAccessible(request.getCustomerId());
        String name = request.getName().trim();
        ensureOpportunityNameUnique(request.getCustomerId(), name, id);
        validateStage(request.getStage());

        String oldStage = opportunity.getStage();
        String targetStage = StringUtils.hasText(request.getStage()) ? request.getStage() : oldStage;
        boolean stageChanged = !oldStage.equals(targetStage);
        if (stageChanged) {
            ensureStageTransitionAllowed(oldStage);
        }
        opportunity.setCustomerId(request.getCustomerId());
        opportunity.setName(name);
        opportunity.setStage(targetStage);
        opportunity.setEstimatedAmount(request.getEstimatedAmount());
        opportunity.setExpectedDate(request.getExpectedDate());
        opportunity.setRemark(request.getRemark());
        opportunityMapper.updateById(opportunity);
        if (stageChanged) {
            appendStageFollowUp(opportunity, oldStage, targetStage);
        }
    }

    @Transactional
    public void updateOpportunityStage(Long id, String stage) {
        validateStage(stage);
        Opportunity opportunity = requireOpportunity(id);
        String oldStage = opportunity.getStage();
        if (oldStage.equals(stage)) {
            return;
        }
        ensureStageTransitionAllowed(oldStage);
        opportunity.setStage(stage);
        opportunityMapper.updateById(opportunity);
        appendStageFollowUp(opportunity, oldStage, stage);
    }

    private Opportunity requireOpportunity(Long id) {
        Opportunity opportunity = opportunityMapper.selectById(id);
        if (opportunity == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "商机不存在");
        }
        if (ownOnly() && !opportunity.getOwnerId().equals(currentUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权访问该商机");
        }
        return opportunity;
    }

    private void ensureOpportunityNameUnique(Long customerId, String name, Long excludeId) {
        Long count = opportunityMapper.selectCount(Wrappers.<Opportunity>lambdaQuery()
                .eq(Opportunity::getCustomerId, customerId)
                .eq(Opportunity::getName, name)
                .ne(excludeId != null, Opportunity::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "该客户下已存在同名商机");
        }
    }

    private void validateStage(String stage) {
        if (StringUtils.hasText(stage) && !OPPORTUNITY_STAGES.contains(stage)) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "商机阶段只能是 INITIAL/NEED_CONFIRMED/QUOTING/WON/LOST");
        }
    }

    private void ensureStageTransitionAllowed(String currentStage) {
        if (FINAL_STAGES.contains(currentStage)) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "已赢单或输单的商机不能变更阶段");
        }
    }

    /**
     * 阶段变更写入客户跟进时间线（跟进方式记为 OTHER），便于销售追溯。
     */
    private void appendStageFollowUp(Opportunity opportunity, String oldStage, String newStage) {
        FollowUp followUp = new FollowUp();
        followUp.setCustomerId(opportunity.getCustomerId());
        followUp.setUserId(currentUserId());
        followUp.setType("OTHER");
        followUp.setContent("商机「" + opportunity.getName() + "」阶段由 " + oldStage
                + " 变更为 " + newStage);
        followUpMapper.insert(followUp);
    }

    private Customer requireAccessible(Long id) {
        Customer customer = customerMapper.selectById(id);
        if (customer == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "客户不存在");
        }
        if (ownOnly() && !customer.getOwnerId().equals(currentUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权访问该客户");
        }
        return customer;
    }

    private void ensureUnique(String name, String phone, Long excludeId) {
        Long count = customerMapper.countByNameAndPhoneIncludingDeleted(name, phone, excludeId);
        if (count != null && count > 0) {
            throw duplicate();
        }
    }

    private BizException duplicate() {
        return new BizException(ErrorCode.DUPLICATE, "该单位与电话已存在");
    }

    private Long resolveOwnerId(Long requestedOwnerId) {
        if ("ADMIN".equals(UserContext.currentRole()) && requestedOwnerId != null) {
            ensureOwnerExists(requestedOwnerId);
            return requestedOwnerId;
        }
        return currentUserId();
    }

    private void ensureOwnerExists(Long ownerId) {
        SysUser owner = sysUserMapper.selectById(ownerId);
        if (owner == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "归属销售不存在");
        }
    }

    private void validateLevel(String level) {
        if (StringUtils.hasText(level) && !Set.of("A", "B", "C").contains(level)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "客户等级只能是 A/B/C");
        }
    }

    private boolean ownOnly() {
        return OWN_ONLY_ROLES.contains(UserContext.currentRole());
    }

    private Long currentUserId() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录或登录已过期");
        }
        return userId;
    }

    private void applyRequest(Customer customer, CustomerSaveReq request, String name, String phone) {
        customer.setName(name);
        customer.setContactName(request.getContactName().trim());
        customer.setPhone(phone);
        customer.setRegion(request.getRegion());
        customer.setLevel(StringUtils.hasText(request.getLevel()) ? request.getLevel() : DEFAULT_LEVEL);
        customer.setTags(request.getTags());
        customer.setRemark(request.getRemark());
    }

    private Map<Long, String> loadOwnerNames(List<Long> ownerIds) {
        List<Long> ids = ownerIds.stream().filter(id -> id != null && id > 0).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return sysUserMapper.selectByIds(ids).stream()
                .collect(Collectors.toMap(SysUser::getId, SysUser::getName, (left, right) -> left));
    }

    private Map<Long, CustomerLastFollowVO> loadLastFollows(List<Long> customerIds) {
        if (customerIds.isEmpty()) {
            return Map.of();
        }
        return customerMapper.selectLastFollowTimes(customerIds).stream()
                .collect(Collectors.toMap(CustomerLastFollowVO::getCustomerId, Function.identity()));
    }

    private List<OpportunityVO> listOpportunities(Long customerId) {
        return opportunityMapper.selectList(Wrappers.<Opportunity>lambdaQuery()
                        .eq(Opportunity::getCustomerId, customerId)
                        .orderByDesc(Opportunity::getId)
                        .last("LIMIT 20"))
                .stream()
                .map(this::toVO)
                .toList();
    }

    private OpportunityVO toVO(Opportunity opportunity) {
        OpportunityVO vo = new OpportunityVO();
        vo.setId(opportunity.getId());
        vo.setCustomerId(opportunity.getCustomerId());
        vo.setName(opportunity.getName());
        vo.setStage(opportunity.getStage());
        vo.setEstimatedAmount(opportunity.getEstimatedAmount());
        vo.setExpectedDate(opportunity.getExpectedDate());
        vo.setOwnerId(opportunity.getOwnerId());
        vo.setCreatedAt(opportunity.getCreatedAt());
        return vo;
    }

    private CustomerVO toVO(Customer customer, String ownerName, CustomerLastFollowVO lastFollow) {
        CustomerVO vo = new CustomerVO();
        vo.setId(customer.getId());
        vo.setName(customer.getName());
        vo.setContactName(customer.getContactName());
        vo.setPhone(customer.getPhone());
        vo.setRegion(customer.getRegion());
        vo.setLevel(customer.getLevel());
        vo.setTags(customer.getTags());
        vo.setOwnerId(customer.getOwnerId());
        vo.setOwnerName(ownerName);
        if (lastFollow != null) {
            vo.setLastFollowAt(lastFollow.getLastFollowAt());
        }
        return vo;
    }
}
