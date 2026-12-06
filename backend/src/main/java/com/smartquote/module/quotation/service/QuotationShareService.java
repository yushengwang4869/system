package com.smartquote.module.quotation.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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
import com.smartquote.module.quotation.vo.QuotationItemVO;
import com.smartquote.module.quotation.vo.ShareVO;
import com.smartquote.module.quotation.vo.SharedQuotationVO;
import com.smartquote.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Set;

/**
 * 报价分享：随机 Token、限时限次访问与公开 PDF 导出。
 */
@Service
@RequiredArgsConstructor
public class QuotationShareService {

    private static final int DEFAULT_EXPIRES_HOURS = 72;
    private static final int DEFAULT_MAX_VISITS = 50;
    private static final String COMPANY_NAME = "智选报价云";
    private static final Set<String> SHAREABLE_STATUSES = Set.of("DRAFT", "APPROVED");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final QuotationShareMapper shareMapper;
    private final QuotationMapper quotationMapper;
    private final QuotationItemMapper quotationItemMapper;
    private final CustomerMapper customerMapper;
    private final QuotationService quotationService;
    private final QuotationExportService quotationExportService;

    @Transactional
    public ShareVO create(Long quotationId, ShareCreateReq request) {
        QuotationDetailVO detail = quotationService.detail(quotationId);
        if (!SHAREABLE_STATUSES.contains(detail.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "当前报价状态不允许分享");
        }
        int expiresInHours = request == null || request.getExpiresInHours() == null
                ? DEFAULT_EXPIRES_HOURS : request.getExpiresInHours();
        int maxVisits = request == null || request.getMaxVisits() == null
                ? DEFAULT_MAX_VISITS : request.getMaxVisits();

        QuotationShare share = new QuotationShare();
        share.setQuotationId(quotationId);
        share.setExpiresAt(LocalDateTime.now().plusHours(expiresInHours));
        share.setMaxVisits(maxVisits);
        share.setVisitCount(0);
        share.setStatus(1);
        share.setCreatedBy(UserContext.currentUserId());
        insertWithRandomToken(share);
        return toShareVO(share);
    }

    @Transactional
    public SharedQuotationVO view(String token) {
        return toSharedVO(loadDetail(token));
    }

    @Transactional
    public ResponseEntity<byte[]> export(String token) {
        return quotationExportService.respond(loadDetail(token), "pdf");
    }

    private QuotationDetailVO loadDetail(String token) {
        QuotationShare share = consume(token);
        Quotation quotation = quotationMapper.selectById(share.getQuotationId());
        if (quotation == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "链接已失效");
        }
        QuotationDetailVO detail = new QuotationDetailVO();
        detail.setId(quotation.getId());
        detail.setQuoteNo(quotation.getQuoteNo());
        detail.setTitle(quotation.getTitle());
        detail.setStatus(quotation.getStatus());
        detail.setCustomerId(quotation.getCustomerId());
        Customer customer = customerMapper.selectById(quotation.getCustomerId());
        detail.setCustomerName(customer == null ? null : customer.getName());
        detail.setDiscountRate(quotation.getDiscountRate());
        detail.setTaxRate(quotation.getTaxRate());
        detail.setTotalAmount(quotation.getTotalAmount());
        detail.setFinalAmount(quotation.getFinalAmount());
        detail.setValidUntil(quotation.getValidUntil());
        detail.setItems(listItems(quotation.getId()));
        return detail;
    }

    private QuotationShare consume(String token) {
        if (token == null || token.isBlank()) {
            throw new BizException(ErrorCode.NOT_FOUND, "链接已失效");
        }
        QuotationShare share = shareMapper.selectByToken(token);
        if (share == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "链接已失效");
        }
        if (share.getStatus() == null || share.getStatus() != 1) {
            throw invalidShare();
        }
        LocalDateTime now = LocalDateTime.now();
        if (share.getExpiresAt() == null || !share.getExpiresAt().isAfter(now)) {
            throw invalidShare();
        }
        if (share.getVisitCount() == null || share.getMaxVisits() == null
                || share.getVisitCount() >= share.getMaxVisits()) {
            throw invalidShare();
        }
        if (shareMapper.incrementVisit(share.getId(), now) != 1) {
            throw invalidShare();
        }
        return share;
    }

    private List<QuotationItemVO> listItems(Long quotationId) {
        return quotationItemMapper.selectList(Wrappers.<QuotationItem>lambdaQuery()
                        .eq(QuotationItem::getQuotationId, quotationId)
                        .orderByAsc(QuotationItem::getSort)
                        .orderByAsc(QuotationItem::getId))
                .stream().map(this::toItemVO).toList();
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

    private SharedQuotationVO toSharedVO(QuotationDetailVO detail) {
        SharedQuotationVO vo = new SharedQuotationVO();
        vo.setQuoteNo(detail.getQuoteNo());
        vo.setTitle(detail.getTitle());
        vo.setCompanyName(COMPANY_NAME);
        vo.setCompanyPhone("");
        vo.setCustomerName(detail.getCustomerName());
        vo.setItems(detail.getItems());
        vo.setDiscountRate(detail.getDiscountRate());
        vo.setFinalAmount(detail.getFinalAmount());
        vo.setValidUntil(detail.getValidUntil());
        return vo;
    }

    private void insertWithRandomToken(QuotationShare share) {
        for (int attempt = 0; attempt < 3; attempt++) {
            share.setId(null);
            share.setToken(randomToken());
            try {
                shareMapper.insert(share);
                return;
            } catch (DuplicateKeyException ex) {
                if (attempt == 2) {
                    throw new BizException(ErrorCode.STATE_CONFLICT, "分享链接生成失败，请重试");
                }
            }
        }
    }

    private String randomToken() {
        byte[] bytes = new byte[24];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private ShareVO toShareVO(QuotationShare share) {
        ShareVO vo = new ShareVO();
        vo.setToken(share.getToken());
        vo.setUrl("/share/" + share.getToken());
        vo.setExpiresAt(share.getExpiresAt());
        vo.setMaxVisits(share.getMaxVisits());
        return vo;
    }

    private BizException invalidShare() {
        return new BizException(ErrorCode.STATE_CONFLICT, "链接已失效");
    }
}
