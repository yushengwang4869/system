package com.smartquote.module.customer.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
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
import com.smartquote.module.customer.vo.CustomerOrderVO;
import com.smartquote.module.customer.vo.CustomerQuotationVO;
import com.smartquote.module.customer.vo.CustomerVO;
import com.smartquote.module.customer.vo.FollowUpVO;
import com.smartquote.module.customer.vo.OpportunityVO;
import com.smartquote.module.system.entity.SysUser;
import com.smartquote.module.system.mapper.SysUserMapper;
import com.smartquote.security.JwtUtil;
import com.smartquote.security.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerMapper customerMapper;

    @Mock
    private FollowUpMapper followUpMapper;

    @Mock
    private OpportunityMapper opportunityMapper;

    @Mock
    private SysUserMapper sysUserMapper;

    private CustomerService customerService;

    @BeforeEach
    void setUp() {
        if (TableInfoHelper.getTableInfo(Customer.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Customer.class);
        }
        if (TableInfoHelper.getTableInfo(Opportunity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Opportunity.class);
        }
        customerService = new CustomerService(customerMapper, followUpMapper, opportunityMapper, sysUserMapper);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void shouldCreateCustomerForSalesWithSelfOwner() {
        loginAs(5L, "SALES");
        when(customerMapper.countByNameAndPhoneIncludingDeleted("测试单位", "13800000000", null)).thenReturn(0L);
        when(customerMapper.insert(any(Customer.class))).thenAnswer(invocation -> {
            Customer customer = invocation.getArgument(0);
            customer.setId(10L);
            return 1;
        });
        CustomerSaveReq request = request();
        request.setOwnerId(99L);

        Long id = customerService.create(request);

        assertThat(id).isEqualTo(10L);
        ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
        verify(customerMapper).insert(captor.capture());
        assertThat(captor.getValue().getOwnerId()).isEqualTo(5L);
        assertThat(captor.getValue().getLevel()).isEqualTo("B");
    }

    @Test
    void shouldAllowAdminToAssignOwner() {
        loginAs(1L, "ADMIN");
        when(customerMapper.countByNameAndPhoneIncludingDeleted("测试单位", "13800000000", null)).thenReturn(0L);
        SysUser owner = new SysUser();
        owner.setId(99L);
        when(sysUserMapper.selectById(99L)).thenReturn(owner);
        when(customerMapper.insert(any(Customer.class))).thenAnswer(invocation -> {
            Customer customer = invocation.getArgument(0);
            customer.setId(11L);
            return 1;
        });
        CustomerSaveReq request = request();
        request.setOwnerId(99L);

        customerService.create(request);

        ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
        verify(customerMapper).insert(captor.capture());
        assertThat(captor.getValue().getOwnerId()).isEqualTo(99L);
    }

    @Test
    void shouldRejectDuplicateNameAndPhone() {
        loginAs(5L, "SALES");
        when(customerMapper.countByNameAndPhoneIncludingDeleted("测试单位", "13800000000", null)).thenReturn(1L);

        assertThatThrownBy(() -> customerService.create(request()))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE);
                    assertThat(ex.getMessage()).isEqualTo("该单位与电话已存在");
                });
        verify(customerMapper, never()).insert(any(Customer.class));
    }

    @Test
    void shouldTranslateUniqueConflict() {
        loginAs(5L, "SALES");
        when(customerMapper.countByNameAndPhoneIncludingDeleted("测试单位", "13800000000", null)).thenReturn(0L);
        when(customerMapper.insert(any(Customer.class))).thenThrow(new DuplicateKeyException("duplicate"));

        assertThatThrownBy(() -> customerService.create(request()))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
    }

    @Test
    void shouldFilterListToOwnCustomersForSales() {
        loginAs(5L, "SALES");
        when(customerMapper.selectPage(any(Page.class), any())).thenAnswer(invocation -> invocation.getArgument(0));

        PageResult<CustomerVO> result = customerService.page(null, null, 77L, 1, 10);

        assertThat(result.getRecords()).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<Customer>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(customerMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("owner_id");
        assertThat(captor.getValue().getParamNameValuePairs()).containsValue(5L);
        assertThat(captor.getValue().getParamNameValuePairs()).doesNotContainValue(77L);
    }

    @Test
    void shouldAllowManagerToListAllOwners() {
        loginAs(2L, "MANAGER");
        when(customerMapper.selectPage(any(Page.class), any())).thenAnswer(invocation -> invocation.getArgument(0));

        customerService.page(null, null, 77L, 1, 10);

        ArgumentCaptor<LambdaQueryWrapper<Customer>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(customerMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("owner_id");
        assertThat(captor.getValue().getParamNameValuePairs()).containsValue(77L);
    }

    @Test
    void shouldForbidSalesAccessingOthersCustomer() {
        loginAs(5L, "SALES");
        Customer other = customer();
        other.setOwnerId(6L);
        when(customerMapper.selectById(9L)).thenReturn(other);
        CustomerSaveReq request = request();

        assertThatThrownBy(() -> customerService.update(9L, request))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
        assertThatThrownBy(() -> customerService.view360(9L))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
        assertThatThrownBy(() -> customerService.delete(9L))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
        verify(customerMapper, never()).updateById(any(Customer.class));
        verify(customerMapper, never()).deleteById(any(Long.class));
    }

    @Test
    void shouldKeepOwnerForSalesUpdate() {
        loginAs(5L, "SALES");
        when(customerMapper.selectById(9L)).thenReturn(customer());
        when(customerMapper.countByNameAndPhoneIncludingDeleted("测试单位", "13800000000", 9L)).thenReturn(0L);
        CustomerSaveReq request = request();
        request.setOwnerId(99L);

        customerService.update(9L, request);

        ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
        verify(customerMapper).updateById(captor.capture());
        assertThat(captor.getValue().getOwnerId()).isEqualTo(5L);
    }

    @Test
    void shouldKeepRemarkWhenUpdateOmitsIt() {
        loginAs(5L, "SALES");
        Customer existing = customer();
        existing.setRemark("老备注");
        when(customerMapper.selectById(9L)).thenReturn(existing);
        when(customerMapper.countByNameAndPhoneIncludingDeleted("测试单位", "13800000000", 9L)).thenReturn(0L);

        customerService.update(9L, request());

        ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
        verify(customerMapper).updateById(captor.capture());
        assertThat(captor.getValue().getRemark()).isEqualTo("老备注");
    }

    @Test
    void shouldReturn360Aggregation() {
        loginAs(1L, "ADMIN");
        when(customerMapper.selectById(9L)).thenReturn(customer());

        FollowUpVO followUp = new FollowUpVO();
        followUp.setId(1L);
        followUp.setContent("电话回访");
        followUp.setCreatedAt(LocalDateTime.of(2026, 12, 5, 10, 0));
        when(followUpMapper.selectRecentByCustomer(9L)).thenReturn(List.of(followUp));

        CustomerQuotationVO quotation = new CustomerQuotationVO();
        quotation.setId(100L);
        quotation.setFinalAmount(new BigDecimal("1000.00"));
        when(customerMapper.selectQuotations(9L)).thenReturn(List.of(quotation));

        CustomerOrderVO order = new CustomerOrderVO();
        order.setId(200L);
        order.setTotalAmount(new BigDecimal("800.00"));
        when(customerMapper.selectOrders(9L)).thenReturn(List.of(order));
        when(customerMapper.selectDealAmount(9L)).thenReturn(new BigDecimal("800.00"));

        Opportunity opportunity = new Opportunity();
        opportunity.setId(300L);
        opportunity.setName("考核平台采购");
        opportunity.setStage("QUOTING");
        when(opportunityMapper.selectList(any())).thenReturn(List.of(opportunity));

        SysUser owner = new SysUser();
        owner.setId(5L);
        owner.setName("销售张三");
        when(sysUserMapper.selectByIds(any())).thenReturn(List.of(owner));

        Customer360VO result = customerService.view360(9L);

        assertThat(result.getCustomer().getOwnerName()).isEqualTo("销售张三");
        assertThat(result.getCustomer().getLastFollowAt()).isEqualTo(followUp.getCreatedAt());
        assertThat(result.getQuotations()).hasSize(1);
        assertThat(result.getOrders()).hasSize(1);
        assertThat(result.getFollowUps()).singleElement()
                .satisfies(item -> assertThat(item.getContent()).isEqualTo("电话回访"));
        assertThat(result.getOpportunities()).singleElement()
                .satisfies(item -> assertThat(item.getStage()).isEqualTo("QUOTING"));
        assertThat(result.getDealAmount()).isEqualByComparingTo("800.00");
    }

    @Test
    void shouldCreateFollowUpForOwnCustomer() {
        loginAs(5L, "SALES");
        when(customerMapper.selectById(9L)).thenReturn(customer());
        when(followUpMapper.insert(any(FollowUp.class))).thenAnswer(invocation -> {
            FollowUp followUp = invocation.getArgument(0);
            followUp.setId(50L);
            return 1;
        });
        FollowUpSaveReq request = new FollowUpSaveReq();
        request.setType("PHONE");
        request.setContent(" 电话回访客户 ");
        request.setNextTime(LocalDateTime.of(2026, 12, 10, 10, 0));

        Long id = customerService.createFollowUp(9L, request);

        assertThat(id).isEqualTo(50L);
        ArgumentCaptor<FollowUp> captor = ArgumentCaptor.forClass(FollowUp.class);
        verify(followUpMapper).insert(captor.capture());
        assertThat(captor.getValue().getCustomerId()).isEqualTo(9L);
        assertThat(captor.getValue().getUserId()).isEqualTo(5L);
        assertThat(captor.getValue().getContent()).isEqualTo("电话回访客户");
        assertThat(captor.getValue().getNextTime()).isEqualTo(request.getNextTime());
    }

    @Test
    void shouldForbidFollowUpOnOthersCustomer() {
        loginAs(5L, "SALES");
        Customer other = customer();
        other.setOwnerId(6L);
        when(customerMapper.selectById(9L)).thenReturn(other);
        FollowUpSaveReq request = new FollowUpSaveReq();
        request.setType("VISIT");
        request.setContent("上门拜访");

        assertThatThrownBy(() -> customerService.createFollowUp(9L, request))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
        verify(followUpMapper, never()).insert(any(FollowUp.class));
    }

    @Test
    void shouldPageFollowUps() {
        loginAs(1L, "ADMIN");
        when(customerMapper.selectById(9L)).thenReturn(customer());
        FollowUpVO item = new FollowUpVO();
        item.setId(1L);
        item.setContent("最近一次跟进");
        when(followUpMapper.selectPageByCustomer(any(Page.class), any())).thenAnswer(invocation -> {
            Page<FollowUpVO> pageRequest = invocation.getArgument(0);
            pageRequest.setRecords(List.of(item));
            pageRequest.setTotal(1);
            return pageRequest;
        });

        PageResult<FollowUpVO> result = customerService.followUpPage(9L, 1, 10);

        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(result.getRecords()).singleElement()
                .satisfies(followUp -> assertThat(followUp.getContent()).isEqualTo("最近一次跟进"));
    }

    @Test
    void shouldCreateOpportunityForOwnCustomer() {
        loginAs(5L, "SALES");
        when(customerMapper.selectById(9L)).thenReturn(customer());
        when(opportunityMapper.selectCount(any())).thenReturn(0L);
        when(opportunityMapper.insert(any(Opportunity.class))).thenAnswer(invocation -> {
            Opportunity opportunity = invocation.getArgument(0);
            opportunity.setId(60L);
            return 1;
        });
        OpportunitySaveReq request = opportunityRequest();

        Long id = customerService.createOpportunity(request);

        assertThat(id).isEqualTo(60L);
        ArgumentCaptor<Opportunity> captor = ArgumentCaptor.forClass(Opportunity.class);
        verify(opportunityMapper).insert(captor.capture());
        assertThat(captor.getValue().getOwnerId()).isEqualTo(5L);
        assertThat(captor.getValue().getStage()).isEqualTo("INITIAL");
        assertThat(captor.getValue().getName()).isEqualTo("考核平台采购");
    }

    @Test
    void shouldRejectDuplicateOpportunityName() {
        loginAs(5L, "SALES");
        when(customerMapper.selectById(9L)).thenReturn(customer());
        when(opportunityMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> customerService.createOpportunity(opportunityRequest()))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
        verify(opportunityMapper, never()).insert(any(Opportunity.class));
    }

    @Test
    void shouldForbidOpportunityOnOthersCustomer() {
        loginAs(5L, "SALES");
        Customer other = customer();
        other.setOwnerId(6L);
        when(customerMapper.selectById(9L)).thenReturn(other);

        assertThatThrownBy(() -> customerService.createOpportunity(opportunityRequest()))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
    }

    @Test
    void shouldWriteFollowUpWhenStageChanges() {
        loginAs(5L, "SALES");
        when(opportunityMapper.selectById(61L)).thenReturn(opportunity("INITIAL"));

        customerService.updateOpportunityStage(61L, "QUOTING");

        ArgumentCaptor<Opportunity> opportunityCaptor = ArgumentCaptor.forClass(Opportunity.class);
        verify(opportunityMapper).updateById(opportunityCaptor.capture());
        assertThat(opportunityCaptor.getValue().getStage()).isEqualTo("QUOTING");

        ArgumentCaptor<FollowUp> followUpCaptor = ArgumentCaptor.forClass(FollowUp.class);
        verify(followUpMapper).insert(followUpCaptor.capture());
        FollowUp followUp = followUpCaptor.getValue();
        assertThat(followUp.getType()).isEqualTo("OTHER");
        assertThat(followUp.getCustomerId()).isEqualTo(9L);
        assertThat(followUp.getUserId()).isEqualTo(5L);
        assertThat(followUp.getContent()).contains("INITIAL").contains("QUOTING");
    }

    @Test
    void shouldRejectChangingFinalStage() {
        loginAs(5L, "SALES");
        when(opportunityMapper.selectById(61L)).thenReturn(opportunity("WON"));

        assertThatThrownBy(() -> customerService.updateOpportunityStage(61L, "LOST"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT));
        verify(opportunityMapper, never()).updateById(any(Opportunity.class));
        verify(followUpMapper, never()).insert(any(FollowUp.class));
    }

    @Test
    void shouldScopeOpportunityListToOwn() {
        loginAs(5L, "SALES");
        when(opportunityMapper.selectPage(any(Page.class), any())).thenAnswer(invocation -> invocation.getArgument(0));

        PageResult<OpportunityVO> result = customerService.opportunityPage(null, null, 77L, 1, 10);

        assertThat(result.getRecords()).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<Opportunity>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(opportunityMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("owner_id");
        assertThat(captor.getValue().getParamNameValuePairs()).containsValue(5L);
        assertThat(captor.getValue().getParamNameValuePairs()).doesNotContainValue(77L);
    }

    @Test
    void shouldForbidUpdatingOthersOpportunity() {
        loginAs(5L, "SALES");
        Opportunity other = opportunity("INITIAL");
        other.setOwnerId(6L);
        when(opportunityMapper.selectById(61L)).thenReturn(other);

        assertThatThrownBy(() -> customerService.updateOpportunityStage(61L, "QUOTING"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
        verify(opportunityMapper, never()).updateById(any(Opportunity.class));
    }

    private Opportunity opportunity(String stage) {
        Opportunity opportunity = new Opportunity();
        opportunity.setId(61L);
        opportunity.setCustomerId(9L);
        opportunity.setName("考核平台采购");
        opportunity.setStage(stage);
        opportunity.setOwnerId(5L);
        return opportunity;
    }

    private OpportunitySaveReq opportunityRequest() {
        OpportunitySaveReq request = new OpportunitySaveReq();
        request.setCustomerId(9L);
        request.setName(" 考核平台采购 ");
        request.setStage("INITIAL");
        request.setEstimatedAmount(new BigDecimal("5000.00"));
        request.setExpectedDate(LocalDateTime.now().toLocalDate());
        return request;
    }

    private void loginAs(Long userId, String role) {
        UserContext.set(new JwtUtil.JwtPayload(userId, "tester", role, "jti",
                Instant.now().plusSeconds(3600)));
    }

    private Customer customer() {
        Customer customer = new Customer();
        customer.setId(9L);
        customer.setName("测试单位");
        customer.setContactName("张三");
        customer.setPhone("13800000000");
        customer.setLevel("B");
        customer.setOwnerId(5L);
        return customer;
    }

    private CustomerSaveReq request() {
        CustomerSaveReq request = new CustomerSaveReq();
        request.setName(" 测试单位 ");
        request.setContactName(" 张三 ");
        request.setPhone(" 13800000000 ");
        request.setLevel("B");
        request.setRegion("华东");
        return request;
    }
}
