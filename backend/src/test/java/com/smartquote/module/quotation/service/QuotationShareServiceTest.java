package com.smartquote.module.quotation.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.customer.entity.Customer;
import com.smartquote.module.customer.mapper.CustomerMapper;
import com.smartquote.module.quotation.dto.ShareCreateReq;
import com.smartquote.module.quotation.entity.Quotation;
import com.smartquote.module.quotation.entity.QuotationItem;
import com.smartquote.module.quotation.entity.QuotationShare;
import com.smartquote.module.quotation.mapper.QuotationItemMapper;
import com.smartquote.module.quotation.mapper.QuotationMapper;
import com.smartquote.module.quotation.mapper.QuotationShareMapper;
import com.smartquote.module.quotation.vo.QuotationDetailVO;
import com.smartquote.module.quotation.vo.ShareVO;
import com.smartquote.module.quotation.vo.SharedQuotationVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuotationShareServiceTest {

    @Mock
    private QuotationShareMapper shareMapper;
    @Mock
    private QuotationMapper quotationMapper;
    @Mock
    private QuotationItemMapper quotationItemMapper;
    @Mock
    private CustomerMapper customerMapper;
    @Mock
    private QuotationService quotationService;
    @Mock
    private QuotationExportService quotationExportService;

    private QuotationShareService shareService;

    @BeforeEach
    void setUp() {
        if (TableInfoHelper.getTableInfo(QuotationItem.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                    QuotationItem.class);
        }
        shareService = new QuotationShareService(shareMapper, quotationMapper, quotationItemMapper,
                customerMapper, quotationService, quotationExportService);
    }

    @Test
    void shouldCreateRandomTokenWithDefaults() {
        QuotationDetailVO detail = new QuotationDetailVO();
        detail.setStatus("DRAFT");
        when(quotationService.detail(100L)).thenReturn(detail);
        LocalDateTime before = LocalDateTime.now();

        ShareVO result = shareService.create(100L, null);

        assertThat(result.getToken()).hasSize(32).matches("[A-Za-z0-9_-]{32}");
        assertThat(result.getUrl()).isEqualTo("/share/" + result.getToken());
        assertThat(result.getMaxVisits()).isEqualTo(50);
        assertThat(result.getExpiresAt()).isBetween(before.plusHours(72), LocalDateTime.now().plusHours(72));
        ArgumentCaptor<QuotationShare> captor = ArgumentCaptor.forClass(QuotationShare.class);
        verify(shareMapper).insert(captor.capture());
        assertThat(captor.getValue().getQuotationId()).isEqualTo(100L);
        assertThat(captor.getValue().getVisitCount()).isZero();
        assertThat(captor.getValue().getStatus()).isEqualTo(1);
    }

    @Test
    void shouldHonorCustomLimitsAndShareableStatus() {
        QuotationDetailVO detail = new QuotationDetailVO();
        detail.setStatus("APPROVED");
        when(quotationService.detail(100L)).thenReturn(detail);
        ShareCreateReq request = new ShareCreateReq();
        request.setExpiresInHours(2);
        request.setMaxVisits(3);

        ShareVO result = shareService.create(100L, request);

        assertThat(result.getMaxVisits()).isEqualTo(3);
        assertThat(result.getExpiresAt()).isAfter(LocalDateTime.now().plusHours(1));
    }

    @Test
    void shouldRejectShareForReadOnlyStatus() {
        QuotationDetailVO detail = new QuotationDetailVO();
        detail.setStatus("PENDING");
        when(quotationService.detail(100L)).thenReturn(detail);

        assertThatThrownBy(() -> shareService.create(100L, null))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT));
        verify(shareMapper, never()).insert(any(QuotationShare.class));
    }

    @Test
    void shouldExposeOnlySharedFieldsAndIncrementVisit() {
        QuotationShare share = validShare();
        Quotation quotation = quotation();
        Customer customer = new Customer();
        customer.setName("某支队");
        customer.setPhone("13800000000");
        customer.setRemark("内部客户备注");
        QuotationItem item = new QuotationItem();
        item.setId(9L);
        item.setProductId(10L);
        item.setProductName("体能考核系统");
        item.setUnit("套");
        item.setQty(2);
        item.setListPrice(new BigDecimal("100.00"));
        item.setDiscountRate(new BigDecimal("0.950"));
        item.setUnitPrice(new BigDecimal("95.00"));
        item.setSubtotal(new BigDecimal("190.00"));
        when(shareMapper.selectByToken("token")).thenReturn(share);
        when(shareMapper.incrementVisit(anyLong(), any())).thenReturn(1);
        when(quotationMapper.selectById(100L)).thenReturn(quotation);
        when(customerMapper.selectById(200L)).thenReturn(customer);
        when(quotationItemMapper.selectList(any())).thenReturn(List.of(item));

        SharedQuotationVO result = shareService.view("token");

        assertThat(result.getCompanyName()).isEqualTo("智选报价云");
        assertThat(result.getCompanyPhone()).isEmpty();
        assertThat(result.getCustomerName()).isEqualTo("某支队");
        assertThat(result.getQuoteNo()).isEqualTo("Q202612060001");
        assertThat(result.getFinalAmount()).isEqualByComparingTo("209.00");
        assertThat(result.getItems()).hasSize(1);
        verify(shareMapper).incrementVisit(anyLong(), any());
    }

    @Test
    void shouldRejectMissingExpiredDisabledAndExhaustedShares() {
        when(shareMapper.selectByToken("missing")).thenReturn(null);
        assertShareFailure("missing", ErrorCode.NOT_FOUND);

        QuotationShare expired = validShare();
        expired.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        when(shareMapper.selectByToken("expired")).thenReturn(expired);
        assertShareFailure("expired", ErrorCode.STATE_CONFLICT);

        QuotationShare disabled = validShare();
        disabled.setStatus(0);
        when(shareMapper.selectByToken("disabled")).thenReturn(disabled);
        assertShareFailure("disabled", ErrorCode.STATE_CONFLICT);

        QuotationShare exhausted = validShare();
        exhausted.setVisitCount(50);
        when(shareMapper.selectByToken("exhausted")).thenReturn(exhausted);
        assertShareFailure("exhausted", ErrorCode.STATE_CONFLICT);
        verify(shareMapper, never()).incrementVisit(anyLong(), any());
    }

    @Test
    void shouldRejectConcurrentVisitBeyondLimitAndDeletedQuotation() {
        when(shareMapper.selectByToken("token")).thenReturn(validShare());
        when(shareMapper.incrementVisit(anyLong(), any())).thenReturn(0);
        assertShareFailure("token", ErrorCode.STATE_CONFLICT);

        when(shareMapper.selectByToken("deleted")).thenReturn(validShare());
        when(shareMapper.incrementVisit(anyLong(), any())).thenReturn(1);
        when(quotationMapper.selectById(100L)).thenReturn(null);
        assertShareFailure("deleted", ErrorCode.NOT_FOUND);
    }

    private void assertShareFailure(String token, ErrorCode errorCode) {
        assertThatThrownBy(() -> shareService.view(token))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(errorCode);
                    assertThat(ex.getMessage()).isEqualTo("链接已失效");
                });
    }

    private QuotationShare validShare() {
        QuotationShare share = new QuotationShare();
        share.setId(1L);
        share.setQuotationId(100L);
        share.setStatus(1);
        share.setExpiresAt(LocalDateTime.now().plusHours(1));
        share.setMaxVisits(50);
        share.setVisitCount(0);
        return share;
    }

    private Quotation quotation() {
        Quotation quotation = new Quotation();
        quotation.setId(100L);
        quotation.setQuoteNo("Q202612060001");
        quotation.setTitle("体能考核方案");
        quotation.setCustomerId(200L);
        quotation.setDiscountRate(new BigDecimal("1.000"));
        quotation.setTaxRate(new BigDecimal("0.100"));
        quotation.setTotalAmount(new BigDecimal("190.00"));
        quotation.setFinalAmount(new BigDecimal("209.00"));
        quotation.setValidUntil(LocalDate.of(2026, 12, 31));
        quotation.setRemark("内部分配备注");
        return quotation;
    }
}
