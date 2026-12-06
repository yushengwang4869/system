package com.smartquote.module.quotation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.customer.entity.Customer;
import com.smartquote.module.quotation.entity.Quotation;
import com.smartquote.module.quotation.entity.QuotationItem;
import com.smartquote.module.quotation.entity.QuotationVersion;
import com.smartquote.module.quotation.mapper.QuotationMapper;
import com.smartquote.module.quotation.mapper.QuotationVersionMapper;
import com.smartquote.module.quotation.vo.VersionDiffVO;
import com.smartquote.module.quotation.vo.VersionVO;
import com.smartquote.module.system.entity.SysUser;
import com.smartquote.module.system.mapper.SysUserMapper;
import com.smartquote.security.JwtUtil;
import com.smartquote.security.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuotationVersionServiceTest {

    @Mock
    private QuotationVersionMapper versionMapper;

    @Mock
    private QuotationMapper quotationMapper;

    @Mock
    private SysUserMapper sysUserMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private QuotationVersionService versionService;

    @BeforeEach
    void setUp() {
        versionService = new QuotationVersionService(versionMapper, quotationMapper, sysUserMapper, objectMapper);
        UserContext.set(new JwtUtil.JwtPayload(5L, "tester", "SALES", "jti",
                Instant.now().plusSeconds(3600)));
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void shouldIncrementVersionAndWriteImmutableSnapshot() throws Exception {
        Quotation quotation = quotation();
        when(sysUserMapper.selectById(5L)).thenReturn(user());

        VersionVO vo = versionService.snapshot(quotation, List.of(item()), customer(), "MANUAL", "首次快照");

        ArgumentCaptor<QuotationVersion> captor = ArgumentCaptor.forClass(QuotationVersion.class);
        verify(versionMapper).insert(captor.capture());
        QuotationVersion saved = captor.getValue();
        assertThat(saved.getVersionNo()).isEqualTo(2);
        assertThat(saved.getVersionType()).isEqualTo("MANUAL");
        assertThat(saved.getCreatedBy()).isEqualTo(5L);
        assertThat(saved.getChangeSummary()).isEqualTo("首次快照");
        assertThat(quotation.getCurrentVersion()).isEqualTo(2);
        verify(quotationMapper).updateById(quotation);
        verify(versionMapper, never()).updateById(any(QuotationVersion.class));

        JsonNode snapshot = objectMapper.readTree(saved.getSnapshot());
        assertThat(snapshot.path("quotationId").asLong()).isEqualTo(100L);
        assertThat(snapshot.path("quoteNo").asText()).isEqualTo("Q202612060001");
        assertThat(snapshot.path("title").asText()).isEqualTo("某支队体能考核方案");
        assertThat(snapshot.path("customer").path("phone").asText()).isEqualTo("138****0000");
        assertThat(snapshot.path("customer").path("contactName").asText()).isEqualTo("张三");
        assertThat(snapshot.path("items").get(0).path("subtotal").decimalValue())
                .isEqualByComparingTo("500.00");
        assertThat(snapshot.path("discountRate").decimalValue()).isEqualByComparingTo("0.950");
        assertThat(snapshot.path("taxRate").decimalValue()).isEqualByComparingTo("0.130");
        assertThat(snapshot.path("totalAmount").decimalValue()).isEqualByComparingTo("475.00");
        assertThat(snapshot.path("finalAmount").decimalValue()).isEqualByComparingTo("536.75");
        assertThat(snapshot.path("validUntil").asText()).isEqualTo("2026-12-31");
        assertThat(snapshot.path("createdAt").asText()).isEqualTo("2026-12-06 12:00:00");
        assertThat(vo.getVersionNo()).isEqualTo(2);
        assertThat(vo.getCreatedByName()).isEqualTo("销售张三");
    }

    @Test
    void shouldGenerateFirstVersionForRollbackDraft() {
        Quotation quotation = quotation();
        quotation.setCurrentVersion(0);
        when(sysUserMapper.selectById(5L)).thenReturn(user());

        VersionVO vo = versionService.snapshot(quotation, List.of(item()), customer(), "MANUAL", "回滚");

        assertThat(vo.getVersionNo()).isEqualTo(1);
        assertThat(quotation.getCurrentVersion()).isEqualTo(1);
    }

    @Test
    void shouldCompareFieldAndItemChanges() throws Exception {
        String from = snapshotJson("方案A", "0.950", "0.130", "100.00", "113.00", "2026-12-31", List.of(
                itemNode(1L, "商品一", 5, "100.00", "500.00"),
                itemNode(2L, "商品二", 1, "20.00", "20.00")));
        String to = snapshotJson("方案B", "0.900", "0.130", "100.00", "110.00", "2026-12-31", List.of(
                itemNode(1L, "商品一", 10, "100.00", "1000.00"),
                itemNode(3L, "商品三", 2, "30.00", "60.00")));

        VersionDiffVO diff = versionService.compare(version(2, from), version(3, to));

        assertThat(diff.getFrom()).isEqualTo(2);
        assertThat(diff.getTo()).isEqualTo(3);
        assertThat(diff.getFields()).extracting(VersionDiffVO.FieldChange::getField)
                .containsExactlyInAnyOrder("title", "discountRate", "finalAmount");
        assertThat(diff.getFields()).filteredOn(change -> change.getField().equals("title"))
                .singleElement().satisfies(change -> {
                    assertThat(change.getFrom()).isEqualTo("方案A");
                    assertThat(change.getTo()).isEqualTo("方案B");
                });
        assertThat(diff.getItems()).hasSize(3);
        assertThat(diff.getItems()).filteredOn(change -> change.getType().equals("MODIFIED"))
                .singleElement().satisfies(change -> {
                    assertThat(change.getProductId()).isEqualTo(1L);
                    assertThat(change.getFields()).extracting(VersionDiffVO.FieldChange::getField)
                            .containsExactlyInAnyOrder("qty", "subtotal");
                });
        assertThat(diff.getItems()).filteredOn(change -> change.getType().equals("REMOVED"))
                .singleElement().satisfies(change -> assertThat(change.getProductId()).isEqualTo(2L));
        assertThat(diff.getItems()).filteredOn(change -> change.getType().equals("ADDED"))
                .singleElement().satisfies(change -> assertThat(change.getProductId()).isEqualTo(3L));
    }

    @Test
    void shouldReturnEmptyDiffForIdenticalSnapshots() throws Exception {
        String snapshot = snapshotJson("方案A", "0.950", "0.130", "100.00", "113.00", "2026-12-31",
                List.of(itemNode(1L, "商品一", 5, "100.00", "500.00")));

        VersionDiffVO diff = versionService.compare(version(2, snapshot), version(3, snapshot));

        assertThat(diff.getFields()).isEmpty();
        assertThat(diff.getItems()).isEmpty();
    }

    @Test
    void shouldParseRollbackContentFromSnapshot() throws Exception {
        String snapshot = snapshotJson("历史方案", "0.950", "0.130", "475.00", "536.75", "2026-12-31", List.of(
                itemNode(1L, "商品一", 5, "100.00", "500.00"),
                itemNode(2L, "商品二", 2, "20.00", "40.00")));

        QuotationVersionService.RollbackContent content =
                versionService.parseRollback(version(2, snapshot));

        assertThat(content.title()).isEqualTo("历史方案");
        assertThat(content.customerId()).isEqualTo(9L);
        assertThat(content.discountRate()).isEqualByComparingTo("0.950");
        assertThat(content.taxRate()).isEqualByComparingTo("0.130");
        assertThat(content.totalAmount()).isEqualByComparingTo("475.00");
        assertThat(content.finalAmount()).isEqualByComparingTo("536.75");
        assertThat(content.validUntil()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(content.items()).hasSize(2);
        assertThat(content.items().get(0).getSort()).isEqualTo(1);
        assertThat(content.items().get(1).getSort()).isEqualTo(2);
        assertThat(content.items().get(1).getProductName()).isEqualTo("商品二");
        assertThat(content.items().get(1).getQty()).isEqualTo(2);
        assertThat(content.items().get(1).getListPrice()).isEqualByComparingTo("20.00");
        assertThat(content.items().get(1).getSubtotal()).isEqualByComparingTo("40.00");
    }

    @Test
    void shouldRejectUnknownOrMissingVersion() {
        assertThatThrownBy(() -> versionService.requireVersion(100L, null))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).isEqualTo("版本号不能为空"));
        assertThatThrownBy(() -> versionService.requireVersion(100L, 9))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID);
                    assertThat(ex.getMessage()).contains("版本不存在");
                });
    }

    private Quotation quotation() {
        Quotation quotation = new Quotation();
        quotation.setId(100L);
        quotation.setQuoteNo("Q202612060001");
        quotation.setTitle("某支队体能考核方案");
        quotation.setCustomerId(9L);
        quotation.setDiscountRate(new BigDecimal("0.950"));
        quotation.setTaxRate(new BigDecimal("0.130"));
        quotation.setTotalAmount(new BigDecimal("475.00"));
        quotation.setFinalAmount(new BigDecimal("536.75"));
        quotation.setValidUntil(LocalDate.of(2026, 12, 31));
        quotation.setCurrentVersion(1);
        quotation.setCreatedAt(LocalDateTime.of(2026, 12, 6, 12, 0, 0));
        return quotation;
    }

    private QuotationItem item() {
        QuotationItem item = new QuotationItem();
        item.setProductId(10L);
        item.setProductName("体技能考核管理系统");
        item.setUnit("套");
        item.setQty(5);
        item.setListPrice(new BigDecimal("100.00"));
        item.setDiscountRate(new BigDecimal("1.000"));
        item.setUnitPrice(new BigDecimal("100.00"));
        item.setSubtotal(new BigDecimal("500.00"));
        item.setSort(1);
        return item;
    }

    private Customer customer() {
        Customer customer = new Customer();
        customer.setId(9L);
        customer.setName("某支队");
        customer.setContactName("张三");
        customer.setPhone("13800000000");
        return customer;
    }

    private SysUser user() {
        SysUser user = new SysUser();
        user.setId(5L);
        user.setName("销售张三");
        return user;
    }

    private QuotationVersion version(int no, String snapshot) {
        QuotationVersion version = new QuotationVersion();
        version.setVersionNo(no);
        version.setSnapshot(snapshot);
        return version;
    }

    private String snapshotJson(String title, String discountRate, String taxRate, String totalAmount,
                                String finalAmount, String validUntil, List<Map<String, Object>> items)
            throws Exception {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("quotationId", 100);
        node.put("quoteNo", "Q202612060001");
        node.put("title", title);
        node.put("customer", Map.of("id", 9, "name", "某支队"));
        node.put("items", items);
        node.put("discountRate", new BigDecimal(discountRate));
        node.put("taxRate", new BigDecimal(taxRate));
        node.put("totalAmount", new BigDecimal(totalAmount));
        node.put("finalAmount", new BigDecimal(finalAmount));
        node.put("validUntil", validUntil);
        node.put("createdAt", "2026-12-06 12:00:00");
        return objectMapper.writeValueAsString(node);
    }

    private Map<String, Object> itemNode(long productId, String productName, int qty,
                                         String listPrice, String subtotal) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("productId", productId);
        node.put("productName", productName);
        node.put("unit", "套");
        node.put("qty", qty);
        node.put("listPrice", new BigDecimal(listPrice));
        node.put("discountRate", BigDecimal.ONE);
        node.put("unitPrice", new BigDecimal(listPrice));
        node.put("subtotal", new BigDecimal(subtotal));
        return node;
    }
}
