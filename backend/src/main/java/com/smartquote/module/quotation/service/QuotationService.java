package com.smartquote.module.quotation.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.common.result.PageResult;
import com.smartquote.module.customer.entity.Customer;
import com.smartquote.module.customer.entity.Opportunity;
import com.smartquote.module.customer.mapper.CustomerMapper;
import com.smartquote.module.customer.mapper.OpportunityMapper;
import com.smartquote.module.product.entity.Product;
import com.smartquote.module.product.mapper.ProductMapper;
import com.smartquote.module.product.service.ProductService;
import com.smartquote.module.quotation.dto.QuotationItemSaveReq;
import com.smartquote.module.quotation.dto.QuotationSaveReq;
import com.smartquote.module.quotation.entity.Quotation;
import com.smartquote.module.quotation.entity.QuotationItem;
import com.smartquote.module.quotation.entity.QuotationVersion;
import com.smartquote.module.quotation.mapper.QuotationItemMapper;
import com.smartquote.module.quotation.mapper.QuotationMapper;
import com.smartquote.module.quotation.vo.QuotationCompareVO;
import com.smartquote.module.quotation.vo.QuotationDetailVO;
import com.smartquote.module.quotation.vo.QuotationItemVO;
import com.smartquote.module.quotation.vo.QuotationListItemVO;
import com.smartquote.module.quotation.vo.VersionDiffVO;
import com.smartquote.module.quotation.vo.VersionVO;
import com.smartquote.module.system.entity.SysUser;
import com.smartquote.module.system.mapper.SysUserMapper;
import com.smartquote.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 报价草稿 CRUD 与明细管理。
 */
@Service
@RequiredArgsConstructor
public class QuotationService {

    private static final long MAX_PAGE_SIZE = 100;
    private static final BigDecimal ONE = new BigDecimal("1.000");
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final Set<String> OWN_ONLY_ROLES = Set.of("SALES", "CUSTOMER");
    private static final Set<String> EDITABLE_STATUSES = Set.of("DRAFT", "REJECTED", "TIMEOUT");
    private static final DateTimeFormatter QUOTE_NO_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final QuotationMapper quotationMapper;
    private final QuotationItemMapper quotationItemMapper;
    private final CustomerMapper customerMapper;
    private final OpportunityMapper opportunityMapper;
    private final ProductMapper productMapper;
    private final ProductService productService;
    private final SysUserMapper sysUserMapper;
    private final QuotationPricingService pricingService;
    private final QuotationVersionService versionService;

    public PageResult<QuotationListItemVO> page(String status, Long customerId, String keyword,
                                                LocalDate start, LocalDate end, long page, long size) {
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        LocalDateTime startTime = start == null ? null : start.atStartOfDay();
        LocalDateTime endTime = end == null ? null : end.plusDays(1).atStartOfDay();
        Page<QuotationListItemVO> pageRequest = new Page<>(safePage, safeSize);
        quotationMapper.selectPageVO(pageRequest, ownOnly() ? currentUserId() : null,
                status, customerId, keyword, startTime, endTime);
        return new PageResult<>(pageRequest.getRecords(), pageRequest.getTotal(), safePage, safeSize);
    }

    @Transactional
    public QuotationDetailVO create(QuotationSaveReq request) {
        Customer customer = requireCustomer(request.getCustomerId());
        validateOpportunity(request.getOpportunityId(), customer.getId());
        validateRates(request);

        Quotation quotation = new Quotation();
        quotation.setTitle(request.getTitle().trim());
        quotation.setCustomerId(customer.getId());
        quotation.setOpportunityId(request.getOpportunityId());
        quotation.setStatus("DRAFT");
        quotation.setDiscountRate(defaultRate(request.getDiscountRate(), ONE));
        quotation.setTaxRate(defaultRate(request.getTaxRate(), ZERO));
        quotation.setValidUntil(request.getValidUntil());
        quotation.setCurrentVersion(1);
        quotation.setOwnerId(currentUserId());
        quotation.setRemark(request.getRemark());

        List<QuotationItem> items = buildItems(request.getItems());
        applyTotals(quotation, items);
        insertQuotation(quotation);
        saveItems(quotation.getId(), items);
        return detail(quotation.getId());
    }

    public QuotationDetailVO detail(Long id) {
        return toDetail(requireAccessible(id));
    }

    @Transactional
    public QuotationDetailVO copy(Long id) {
        Quotation source = requireAccessible(id);
        List<QuotationItem> sourceItems = listItems(id);

        Quotation copy = new Quotation();
        String title = source.getTitle() + "（副本）";
        copy.setTitle(title.length() > 64 ? title.substring(0, 64) : title);
        copy.setCustomerId(source.getCustomerId());
        copy.setOpportunityId(source.getOpportunityId());
        copy.setStatus("DRAFT");
        copy.setDiscountRate(source.getDiscountRate());
        copy.setTaxRate(source.getTaxRate());
        copy.setValidUntil(source.getValidUntil());
        copy.setCurrentVersion(1);
        copy.setOwnerId(currentUserId());
        copy.setRemark(source.getRemark());

        List<QuotationItem> items = sourceItems.stream().map(item -> {
            QuotationItem copied = new QuotationItem();
            copied.setProductId(item.getProductId());
            copied.setProductName(item.getProductName());
            copied.setUnit(item.getUnit());
            copied.setQty(item.getQty());
            copied.setListPrice(item.getListPrice());
            copied.setDiscountRate(item.getDiscountRate());
            copied.setUnitPrice(item.getUnitPrice());
            copied.setSubtotal(item.getSubtotal());
            copied.setSort(item.getSort());
            return copied;
        }).toList();
        applyTotals(copy, items);
        insertQuotation(copy);
        saveItems(copy.getId(), items);
        return detail(copy.getId());
    }

    @Transactional
    public QuotationDetailVO update(Long id, QuotationSaveReq request) {
        Quotation quotation = requireEditable(id);
        Customer customer = requireCustomer(request.getCustomerId());
        validateOpportunity(request.getOpportunityId(), customer.getId());
        validateRates(request);

        quotation.setTitle(request.getTitle().trim());
        quotation.setCustomerId(customer.getId());
        quotation.setOpportunityId(request.getOpportunityId());
        quotation.setDiscountRate(defaultRate(request.getDiscountRate(), ONE));
        quotation.setTaxRate(defaultRate(request.getTaxRate(), ZERO));
        quotation.setValidUntil(request.getValidUntil());
        if (request.getRemark() != null) {
            quotation.setRemark(request.getRemark());
        }

        List<QuotationItem> items;
        if (request.getItems() != null) {
            quotationItemMapper.delete(Wrappers.<QuotationItem>lambdaQuery()
                    .eq(QuotationItem::getQuotationId, id));
            items = buildItems(request.getItems());
            saveItems(id, items);
        } else {
            items = listItems(id);
        }
        applyTotals(quotation, items);
        quotation.setUpdatedAt(LocalDateTime.now());
        quotationMapper.updateById(quotation);
        return toDetail(quotation);
    }

    @Transactional
    public void delete(Long id) {
        Quotation quotation = requireAccessible(id);
        if (!"DRAFT".equals(quotation.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "仅草稿报价可删除");
        }
        quotationMapper.deleteById(id);
    }

    @Transactional
    public QuotationItemVO addItem(Long quotationId, QuotationItemSaveReq request) {
        Quotation quotation = requireEditable(quotationId);
        List<QuotationItem> items = listItems(quotationId);
        int nextSort = items.stream().mapToInt(item -> item.getSort() == null ? 0 : item.getSort())
                .max().orElse(0) + 1;
        QuotationItem item = buildItem(request, nextSort);
        item.setQuotationId(quotationId);
        quotationItemMapper.insert(item);
        recalculate(quotation, listItems(quotationId));
        return toItemVO(item);
    }

    @Transactional
    public QuotationItemVO updateItem(Long quotationId, Long itemId, QuotationItemSaveReq request) {
        Quotation quotation = requireEditable(quotationId);
        QuotationItem existing = requireItem(quotationId, itemId);
        QuotationItem item = buildItem(request, existing.getSort());
        item.setId(existing.getId());
        item.setQuotationId(quotationId);
        quotationItemMapper.updateById(item);
        recalculate(quotation, listItems(quotationId));
        return toItemVO(item);
    }

    @Transactional
    public void deleteItem(Long quotationId, Long itemId) {
        Quotation quotation = requireEditable(quotationId);
        requireItem(quotationId, itemId);
        quotationItemMapper.deleteById(itemId);
        recalculate(quotation, listItems(quotationId));
    }

    @Transactional
    public VersionVO createVersion(Long id, String changeSummary) {
        Quotation quotation = requireAccessible(id);
        Customer customer = customerMapper.selectById(quotation.getCustomerId());
        return versionService.snapshot(quotation, listItems(id), customer, "MANUAL", changeSummary);
    }

    public List<VersionVO> listVersions(Long id) {
        requireAccessible(id);
        return versionService.list(id);
    }

    public VersionDiffVO compareVersions(Long id, Integer from, Integer to) {
        requireAccessible(id);
        if (from == null || to == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "对比版本号不能为空");
        }
        return versionService.compare(versionService.requireVersion(id, from),
                versionService.requireVersion(id, to));
    }

    /**
     * 回滚：以旧版本快照为基础新建草稿（价格取快照），并生成新草稿的首个版本。
     */
    @Transactional
    public QuotationDetailVO rollback(Long id, Integer versionNo) {
        Quotation source = requireAccessible(id);
        QuotationVersion version = versionService.requireVersion(id, versionNo);
        QuotationVersionService.RollbackContent content = versionService.parseRollback(version);

        Quotation draft = new Quotation();
        draft.setTitle(content.title());
        draft.setCustomerId(content.customerId());
        draft.setStatus("DRAFT");
        draft.setDiscountRate(content.discountRate());
        draft.setTaxRate(content.taxRate());
        draft.setTotalAmount(content.totalAmount());
        draft.setFinalAmount(content.finalAmount());
        draft.setValidUntil(content.validUntil());
        draft.setCurrentVersion(0);
        draft.setOwnerId(currentUserId());
        insertQuotation(draft);

        List<QuotationItem> items = content.items();
        saveItems(draft.getId(), items);
        Customer customer = customerMapper.selectById(draft.getCustomerId());
        versionService.snapshot(draft, items, customer, "MANUAL",
                "回滚自 " + source.getQuoteNo() + " v" + versionNo);
        return detail(draft.getId());
    }

    /**
     * 多方案对比：2–4 份同客户报价，按商品对齐明细并标记差异。
     */
    public QuotationCompareVO compareQuotations(List<Long> ids) {
        if (ids == null || ids.size() < 2) {
            throw new BizException(ErrorCode.PARAM_INVALID, "至少选择两份报价进行对比");
        }
        if (ids.size() > 4) {
            throw new BizException(ErrorCode.PARAM_INVALID, "最多同时对比四份报价");
        }
        if (ids.stream().distinct().count() != ids.size()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "对比报价不能重复");
        }
        List<Quotation> quotations = ids.stream().map(this::requireAccessible).toList();
        if (quotations.stream().map(Quotation::getCustomerId).distinct().count() > 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "仅支持同一客户的报价对比");
        }

        Map<Long, List<QuotationItem>> itemsByQuotation = new LinkedHashMap<>();
        quotations.forEach(quotation -> itemsByQuotation.put(quotation.getId(), listItems(quotation.getId())));

        QuotationCompareVO result = new QuotationCompareVO();
        result.setQuotations(quotations.stream().map(quotation -> {
            QuotationCompareVO.CompareQuotationVO vo = new QuotationCompareVO.CompareQuotationVO();
            vo.setId(quotation.getId());
            vo.setQuoteNo(quotation.getQuoteNo());
            vo.setTitle(quotation.getTitle());
            vo.setStatus(quotation.getStatus());
            vo.setDiscountRate(quotation.getDiscountRate());
            vo.setTaxRate(quotation.getTaxRate());
            vo.setTotalAmount(quotation.getTotalAmount());
            vo.setFinalAmount(quotation.getFinalAmount());
            vo.setItemCount(itemsByQuotation.get(quotation.getId()).size());
            vo.setValidUntil(quotation.getValidUntil());
            return vo;
        }).toList());

        Map<Long, QuotationCompareVO.CompareItemVO> rows = new LinkedHashMap<>();
        quotations.forEach(quotation -> itemsByQuotation.get(quotation.getId()).forEach(item ->
                rows.computeIfAbsent(item.getProductId(), productId -> {
                    QuotationCompareVO.CompareItemVO row = new QuotationCompareVO.CompareItemVO();
                    row.setProductId(productId);
                    row.setProductName(item.getProductName());
                    row.setUnit(item.getUnit());
                    row.setCells(new ArrayList<>());
                    return row;
                })));
        rows.values().forEach(row -> {
            quotations.forEach(quotation -> {
                QuotationItem match = itemsByQuotation.get(quotation.getId()).stream()
                        .filter(item -> item.getProductId().equals(row.getProductId()))
                        .findFirst().orElse(null);
                row.getCells().add(compareCell(quotation.getId(), match));
            });
            row.setDifferent(isDifferentCell(row.getCells()));
        });
        result.setItems(new ArrayList<>(rows.values()));
        return result;
    }

    private QuotationCompareVO.ItemCellVO compareCell(Long quotationId, QuotationItem item) {
        if (item == null) {
            return new QuotationCompareVO.ItemCellVO(quotationId, false, null, null, null, null, null);
        }
        return new QuotationCompareVO.ItemCellVO(quotationId, true, item.getQty(), item.getListPrice(),
                item.getDiscountRate(), item.getUnitPrice(), item.getSubtotal());
    }

    private boolean isDifferentCell(List<QuotationCompareVO.ItemCellVO> cells) {
        if (cells.stream().anyMatch(cell -> !cell.getPresent())) {
            return true;
        }
        QuotationCompareVO.ItemCellVO first = cells.get(0);
        return cells.stream().skip(1).anyMatch(cell ->
                !first.getQty().equals(cell.getQty())
                        || first.getListPrice().compareTo(cell.getListPrice()) != 0
                        || first.getDiscountRate().compareTo(cell.getDiscountRate()) != 0
                        || first.getUnitPrice().compareTo(cell.getUnitPrice()) != 0
                        || first.getSubtotal().compareTo(cell.getSubtotal()) != 0);
    }

    private void recalculate(Quotation quotation, List<QuotationItem> items) {
        applyTotals(quotation, items);
        quotation.setUpdatedAt(LocalDateTime.now());
        quotationMapper.updateById(quotation);
    }

    private Quotation requireAccessible(Long id) {
        Quotation quotation = quotationMapper.selectById(id);
        if (quotation == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "报价不存在: " + id);
        }
        if (ownOnly() && !quotation.getOwnerId().equals(currentUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权访问该报价: " + quotation.getQuoteNo());
        }
        return quotation;
    }

    private Quotation requireEditable(Long id) {
        Quotation quotation = requireAccessible(id);
        if (!EDITABLE_STATUSES.contains(quotation.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "当前报价状态不允许编辑");
        }
        return quotation;
    }

    private Customer requireCustomer(Long customerId) {
        Customer customer = customerMapper.selectById(customerId);
        if (customer == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "客户不存在");
        }
        if (ownOnly() && !customer.getOwnerId().equals(currentUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权使用该客户");
        }
        return customer;
    }

    private void validateOpportunity(Long opportunityId, Long customerId) {
        if (opportunityId == null) {
            return;
        }
        Opportunity opportunity = opportunityMapper.selectById(opportunityId);
        if (opportunity == null || !opportunity.getCustomerId().equals(customerId)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "商机不存在或不属于该客户");
        }
    }

    private void validateRates(QuotationSaveReq request) {
        if (request.getDiscountRate() != null) {
            pricingService.validateDiscount(request.getDiscountRate(), "整单折扣");
        }
        if (request.getTaxRate() != null) {
            pricingService.validateTaxRate(request.getTaxRate());
        }
    }

    private List<QuotationItem> buildItems(List<QuotationItemSaveReq> requests) {
        if (requests == null || requests.isEmpty()) {
            return List.of();
        }
        List<QuotationItem> items = new java.util.ArrayList<>(requests.size());
        for (int index = 0; index < requests.size(); index++) {
            items.add(buildItem(requests.get(index), index + 1));
        }
        return items;
    }

    private QuotationItem buildItem(QuotationItemSaveReq request, int sort) {
        if (request.getQty() == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "数量不能为空");
        }
        Product product = productMapper.selectById(request.getProductId());
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "商品不存在或已下架");
        }
        int minQty = product.getMinQty() == null ? 1 : product.getMinQty();
        Integer maxQty = product.getMaxQty();
        if (request.getQty() < minQty || (maxQty != null && request.getQty() > maxQty)) {
            String range = maxQty == null ? "不少于 " + minQty : minQty + "–" + maxQty;
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "商品「" + product.getName() + "」数量需 " + range);
        }
        BigDecimal discount = defaultRate(request.getDiscountRate(), ONE);
        BigDecimal listPrice = productService.resolvePrice(product.getId(), request.getQty());
        QuotationPricingService.ItemAmount amount =
                pricingService.calculateItem(listPrice, request.getQty(), discount);

        QuotationItem item = new QuotationItem();
        item.setProductId(product.getId());
        item.setProductName(product.getName());
        item.setUnit(product.getUnit());
        item.setQty(request.getQty());
        item.setListPrice(listPrice);
        item.setDiscountRate(discount);
        item.setUnitPrice(amount.unitPrice());
        item.setSubtotal(amount.subtotal());
        item.setSort(sort);
        return item;
    }

    private void applyTotals(Quotation quotation, List<QuotationItem> items) {
        QuotationPricingService.Totals totals =
                pricingService.calculateTotals(items, quotation.getDiscountRate(), quotation.getTaxRate());
        quotation.setTotalAmount(totals.totalAmount());
        quotation.setFinalAmount(totals.finalAmount());
    }

    private void saveItems(Long quotationId, List<QuotationItem> items) {
        for (QuotationItem item : items) {
            item.setQuotationId(quotationId);
            quotationItemMapper.insert(item);
        }
    }

    private void insertQuotation(Quotation quotation) {
        String prefix = "Q" + LocalDate.now().format(QUOTE_NO_DATE);
        for (int attempt = 0; attempt < 5; attempt++) {
            String maxQuoteNo = quotationMapper.selectMaxQuoteNo(prefix);
            int sequence = 1;
            if (maxQuoteNo != null && maxQuoteNo.length() > prefix.length()) {
                try {
                    sequence = Integer.parseInt(maxQuoteNo.substring(prefix.length())) + 1;
                } catch (NumberFormatException ignored) {
                    sequence = 1;
                }
            }
            quotation.setId(null);
            quotation.setQuoteNo(prefix + String.format("%04d", sequence));
            try {
                quotationMapper.insert(quotation);
                return;
            } catch (DuplicateKeyException ex) {
                // 单号冲突时重试
            }
        }
        throw new BizException(ErrorCode.STATE_CONFLICT, "报价单号生成失败，请重试");
    }

    private List<QuotationItem> listItems(Long quotationId) {
        return quotationItemMapper.selectList(Wrappers.<QuotationItem>lambdaQuery()
                .eq(QuotationItem::getQuotationId, quotationId)
                .orderByAsc(QuotationItem::getSort)
                .orderByAsc(QuotationItem::getId));
    }

    private QuotationItem requireItem(Long quotationId, Long itemId) {
        QuotationItem item = quotationItemMapper.selectById(itemId);
        if (item == null || !item.getQuotationId().equals(quotationId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "报价明细不存在");
        }
        return item;
    }

    private QuotationDetailVO toDetail(Quotation quotation) {
        QuotationDetailVO vo = new QuotationDetailVO();
        vo.setId(quotation.getId());
        vo.setQuoteNo(quotation.getQuoteNo());
        vo.setTitle(quotation.getTitle());
        vo.setStatus(quotation.getStatus());
        vo.setCustomerId(quotation.getCustomerId());
        Customer customer = customerMapper.selectById(quotation.getCustomerId());
        vo.setCustomerName(customer == null ? null : customer.getName());
        vo.setOwnerId(quotation.getOwnerId());
        SysUser owner = sysUserMapper.selectById(quotation.getOwnerId());
        vo.setOwnerName(owner == null ? null : owner.getName());
        vo.setDiscountRate(quotation.getDiscountRate());
        vo.setTaxRate(quotation.getTaxRate());
        vo.setTotalAmount(quotation.getTotalAmount());
        vo.setFinalAmount(quotation.getFinalAmount());
        vo.setValidUntil(quotation.getValidUntil());
        vo.setCurrentVersion(quotation.getCurrentVersion());
        vo.setLockedAt(quotation.getLockedAt());
        vo.setUpdatedAt(quotation.getUpdatedAt());
        vo.setItems(listItems(quotation.getId()).stream().map(this::toItemVO).toList());
        return vo;
    }

    private QuotationItemVO toItemVO(QuotationItem item) {
        QuotationItemVO vo = new QuotationItemVO();
        vo.setId(item.getId());
        vo.setProductId(item.getProductId());
        vo.setProductName(item.getProductName());
        vo.setUnit(item.getUnit());
        vo.setQty(item.getQty());
        vo.setListPrice(item.getListPrice());
        vo.setDiscountRate(item.getDiscountRate());
        vo.setUnitPrice(item.getUnitPrice());
        vo.setSubtotal(item.getSubtotal());
        return vo;
    }

    private BigDecimal defaultRate(BigDecimal value, BigDecimal fallback) {
        return value == null ? fallback : value;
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
}
