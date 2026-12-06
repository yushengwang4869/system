package com.smartquote.module.quotation.controller;

import com.smartquote.common.result.Result;
import com.smartquote.module.quotation.service.QuotationShareService;
import com.smartquote.module.quotation.vo.SharedQuotationVO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 免登录报价分享接口。
 */
@RestController
@RequestMapping("/api/v1/share")
@RequiredArgsConstructor
public class ShareController {

    private final QuotationShareService quotationShareService;

    @GetMapping("/{token}")
    public Result<SharedQuotationVO> detail(@PathVariable String token) {
        return Result.ok(quotationShareService.view(token));
    }

    @GetMapping("/{token}/export")
    public ResponseEntity<byte[]> export(@PathVariable String token) {
        return quotationShareService.export(token);
    }
}
