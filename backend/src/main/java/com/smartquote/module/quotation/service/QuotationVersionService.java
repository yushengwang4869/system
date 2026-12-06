package com.smartquote.module.quotation.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.JsonProcessingException;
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
import com.smartquote.module.system.mapper.SysUserMapper;
import com.smartquote.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 报价版本快照：生成、查询、对比与回滚内容解析。快照只增不改。
 */
@Service
@RequiredArgsConstructor
public class QuotationVersionService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final QuotationVersionMapper versionMapper;
    private final QuotationMapper quotationMapper;
    private final SysUserMapper sysUserMapper;
    private final ObjectMapper objectMapper;

    /**
     * 生成快照：version_no = current_version + 1，并在同一事务内更新报价当前版本号。
     */
    @Transactional
    public VersionVO snapshot(Quotation quotation, List<QuotationItem> items, Customer customer,
                              String versionType, String changeSummary) {
        int versionNo = (quotation.getCurrentVersion() == null ? 0 : quotation.getCurrentVersion()) + 1;

        QuotationVersion version = new QuotationVersion();
        version.setQuotationId(quotation.getId());
        version.setVersionNo(versionNo);
        version.setVersionType(versionType);
        version.setChangeSummary(changeSummary);
        version.setCreatedBy(currentUserId());
        version.setSnapshot(buildSnapshot(quotation, items, customer));
        versionMapper.insert(version);

        quotation.setCurrentVersion(versionNo);
        quotation.setUpdatedAt(LocalDateTime.now());
        quotationMapper.updateById(quotation);
        return toVO(version);
    }

    public List<VersionVO> list(Long quotationId) {
        return versionMapper.selectList(Wrappers.<QuotationVersion>lambdaQuery()
                        .eq(QuotationVersion::getQuotationId, quotationId)
                        .orderByDesc(QuotationVersion::getVersionNo))
                .stream().map(this::toVO).toList();
    }

    public QuotationVersion requireVersion(Long quotationId, Integer versionNo) {
        if (versionNo == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "版本号不能为空");
        }
        QuotationVersion version = versionMapper.selectOne(Wrappers.<QuotationVersion>lambdaQuery()
                .eq(QuotationVersion::getQuotationId, quotationId)
                .eq(QuotationVersion::getVersionNo, versionNo));
        if (version == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "版本不存在: v" + versionNo);
        }
        return version;
    }

    /**
     * 对比两个版本：整单字段差异 + 按商品匹配的明细差异（ADDED/REMOVED/MODIFIED）。
     */
    public VersionDiffVO compare(QuotationVersion from, QuotationVersion to) {
        JsonNode fromNode = readTree(from.getSnapshot());
        JsonNode toNode = readTree(to.getSnapshot());

        VersionDiffVO diff = new VersionDiffVO();
        diff.setFrom(from.getVersionNo());
        diff.setTo(to.getVersionNo());

        List<VersionDiffVO.FieldChange> fields = new ArrayList<>();
        compareText(fields, "title", fromNode, toNode);
        compareDecimal(fields, "discountRate", fromNode, toNode);
        compareDecimal(fields, "taxRate", fromNode, toNode);
        compareDecimal(fields, "totalAmount", fromNode, toNode);
        compareDecimal(fields, "finalAmount", fromNode, toNode);
        compareText(fields, "validUntil", fromNode, toNode);
        diff.setFields(fields);

        Map<Long, JsonNode> fromItems = itemsByProduct(fromNode);
        Map<Long, JsonNode> toItems = itemsByProduct(toNode);
        List<VersionDiffVO.ItemChange> itemChanges = new ArrayList<>();
        fromItems.forEach((productId, fromItem) -> {
            JsonNode toItem = toItems.get(productId);
            if (toItem == null) {
                itemChanges.add(new VersionDiffVO.ItemChange(productId, fromItem.path("productName").asText(),
                        "REMOVED", List.of()));
                return;
            }
            List<VersionDiffVO.FieldChange> itemFields = new ArrayList<>();
            compareText(itemFields, "productName", fromItem, toItem);
            compareNumber(itemFields, "qty", fromItem, toItem);
            compareDecimal(itemFields, "listPrice", fromItem, toItem);
            compareDecimal(itemFields, "discountRate", fromItem, toItem);
            compareDecimal(itemFields, "unitPrice", fromItem, toItem);
            compareDecimal(itemFields, "subtotal", fromItem, toItem);
            if (!itemFields.isEmpty()) {
                itemChanges.add(new VersionDiffVO.ItemChange(productId, toItem.path("productName").asText(),
                        "MODIFIED", itemFields));
            }
        });
        toItems.forEach((productId, toItem) -> {
            if (!fromItems.containsKey(productId)) {
                itemChanges.add(new VersionDiffVO.ItemChange(productId, toItem.path("productName").asText(),
                        "ADDED", List.of()));
            }
        });
        diff.setItems(itemChanges);
        return diff;
    }

    /**
     * 解析快照为回滚内容：价格与金额直接取快照，不重新读取商品现价。
     */
    public RollbackContent parseRollback(QuotationVersion version) {
        JsonNode node = readTree(version.getSnapshot());
        List<QuotationItem> items = new ArrayList<>();
        JsonNode itemNodes = node.path("items");
        for (int index = 0; index < itemNodes.size(); index++) {
            JsonNode itemNode = itemNodes.get(index);
            QuotationItem item = new QuotationItem();
            item.setProductId(itemNode.path("productId").asLong());
            item.setProductName(itemNode.path("productName").asText());
            item.setUnit(itemNode.path("unit").asText());
            item.setQty(itemNode.path("qty").asInt());
            item.setListPrice(decimal(itemNode, "listPrice"));
            item.setDiscountRate(decimal(itemNode, "discountRate"));
            item.setUnitPrice(decimal(itemNode, "unitPrice"));
            item.setSubtotal(decimal(itemNode, "subtotal"));
            item.setSort(index + 1);
            items.add(item);
        }
        String validUntil = node.path("validUntil").isTextual() ? node.path("validUntil").asText() : null;
        return new RollbackContent(
                node.path("title").asText(),
                node.path("customer").path("id").asLong(),
                decimal(node, "discountRate"),
                decimal(node, "taxRate"),
                decimal(node, "totalAmount"),
                decimal(node, "finalAmount"),
                validUntil == null ? null : LocalDate.parse(validUntil),
                items);
    }

    private String buildSnapshot(Quotation quotation, List<QuotationItem> items, Customer customer) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("quotationId", quotation.getId());
        snapshot.put("quoteNo", quotation.getQuoteNo());
        snapshot.put("title", quotation.getTitle());
        Map<String, Object> customerNode = new LinkedHashMap<>();
        customerNode.put("id", quotation.getCustomerId());
        if (customer != null) {
            customerNode.put("name", customer.getName());
            customerNode.put("contactName", customer.getContactName());
            customerNode.put("phone", maskPhone(customer.getPhone()));
        }
        snapshot.put("customer", customerNode);
        snapshot.put("items", items.stream().map(item -> {
            Map<String, Object> node = new LinkedHashMap<String, Object>();
            node.put("productId", item.getProductId());
            node.put("productName", item.getProductName());
            node.put("unit", item.getUnit());
            node.put("qty", item.getQty());
            node.put("listPrice", item.getListPrice());
            node.put("discountRate", item.getDiscountRate());
            node.put("unitPrice", item.getUnitPrice());
            node.put("subtotal", item.getSubtotal());
            node.put("sort", item.getSort());
            return node;
        }).toList());
        snapshot.put("discountRate", quotation.getDiscountRate());
        snapshot.put("taxRate", quotation.getTaxRate());
        snapshot.put("totalAmount", quotation.getTotalAmount());
        snapshot.put("finalAmount", quotation.getFinalAmount());
        snapshot.put("validUntil", quotation.getValidUntil() == null ? null : quotation.getValidUntil().toString());
        LocalDateTime createdAt = quotation.getCreatedAt() == null ? LocalDateTime.now() : quotation.getCreatedAt();
        snapshot.put("createdAt", createdAt.format(DATE_TIME));
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("报价快照序列化失败", ex);
        }
    }

    private Map<Long, JsonNode> itemsByProduct(JsonNode snapshot) {
        Map<Long, JsonNode> items = new LinkedHashMap<>();
        snapshot.path("items").forEach(item -> items.put(item.path("productId").asLong(), item));
        return items;
    }

    private void compareText(List<VersionDiffVO.FieldChange> changes, String field, JsonNode from, JsonNode to) {
        String fromValue = from.path(field).isTextual() ? from.path(field).asText() : null;
        String toValue = to.path(field).isTextual() ? to.path(field).asText() : null;
        if (!Objects.equals(fromValue, toValue)) {
            changes.add(new VersionDiffVO.FieldChange(field, fromValue, toValue));
        }
    }

    private void compareDecimal(List<VersionDiffVO.FieldChange> changes, String field, JsonNode from, JsonNode to) {
        BigDecimal fromValue = decimal(from, field);
        BigDecimal toValue = decimal(to, field);
        if (fromValue.compareTo(toValue) != 0) {
            changes.add(new VersionDiffVO.FieldChange(field, fromValue, toValue));
        }
    }

    private void compareNumber(List<VersionDiffVO.FieldChange> changes, String field, JsonNode from, JsonNode to) {
        int fromValue = from.path(field).asInt();
        int toValue = to.path(field).asInt();
        if (fromValue != toValue) {
            changes.add(new VersionDiffVO.FieldChange(field, fromValue, toValue));
        }
    }

    private BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? BigDecimal.ZERO : value.decimalValue();
    }

    private JsonNode readTree(String snapshot) {
        try {
            return objectMapper.readTree(snapshot);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("报价快照解析失败", ex);
        }
    }

    private String maskPhone(String phone) {
        if (phone == null) {
            return null;
        }
        if (phone.length() < 7) {
            return "****";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private VersionVO toVO(QuotationVersion version) {
        VersionVO vo = new VersionVO();
        vo.setId(version.getId());
        vo.setQuotationId(version.getQuotationId());
        vo.setVersionNo(version.getVersionNo());
        vo.setVersionType(version.getVersionType());
        vo.setChangeSummary(version.getChangeSummary());
        vo.setCreatedBy(version.getCreatedBy());
        if (version.getCreatedBy() != null) {
            var creator = sysUserMapper.selectById(version.getCreatedBy());
            vo.setCreatedByName(creator == null ? null : creator.getName());        }
        vo.setCreatedAt(version.getCreatedAt());
        vo.setSnapshot(version.getSnapshot());
        return vo;
    }

    private Long currentUserId() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录或登录已过期");
        }
        return userId;
    }

    public record RollbackContent(String title, Long customerId, BigDecimal discountRate, BigDecimal taxRate,
                                  BigDecimal totalAmount, BigDecimal finalAmount, LocalDate validUntil,
                                  List<QuotationItem> items) {
    }
}
