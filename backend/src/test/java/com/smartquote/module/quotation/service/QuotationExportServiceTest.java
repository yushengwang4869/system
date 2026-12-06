package com.smartquote.module.quotation.service;

import com.lowagie.text.pdf.PdfReader;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.quotation.vo.QuotationDetailVO;
import com.smartquote.module.quotation.vo.QuotationItemVO;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuotationExportServiceTest {

    private final QuotationExportService exportService = new QuotationExportService();

    @Test
    void shouldExportExcelWithChineseAndTwoDecimalAmounts() throws Exception {
        byte[] bytes = exportService.exportExcel(detail());

        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEqualTo("报价单号");
            assertThat(sheet.getRow(0).getCell(1).getStringCellValue()).isEqualTo("Q202612060001");
            assertThat(sheet.getRow(2).getCell(1).getStringCellValue()).isEqualTo("某应急支队");
            assertThat(sheet.getRow(3).getCell(1).getStringCellValue()).isEqualTo("2026-12-31");
            assertThat(sheet.getRow(7).getCell(0).getStringCellValue()).isEqualTo("商品名称");
            assertThat(sheet.getRow(8).getCell(0).getStringCellValue()).isEqualTo("体技能考核管理系统");
            assertThat(sheet.getRow(8).getCell(2).getNumericCellValue()).isEqualTo(5d);
            assertThat(formatter.formatCellValue(sheet.getRow(8).getCell(6))).isEqualTo("500.00");
            assertThat(formatter.formatCellValue(sheet.getRow(5).getCell(1))).isEqualTo("0.950");
            assertThat(formatter.formatCellValue(sheet.getRow(6).getCell(1))).isEqualTo("0.130");
            assertThat(formatter.formatCellValue(sheet.getRow(9).getCell(1))).isEqualTo("475.00");
            assertThat(formatter.formatCellValue(sheet.getRow(10).getCell(1))).isEqualTo("536.75");
        }
    }

    @Test
    void shouldExportPdfWithHeaderItemsTotalsAndValidUntil() throws Exception {
        byte[] bytes = exportService.exportPdf(detail());

        PdfReader reader = new PdfReader(bytes);
        assertThat(reader.getNumberOfPages()).isEqualTo(1);
        String content = new String(reader.getPageContent(1), StandardCharsets.ISO_8859_1)
                .replace("\\t", "\t").replace("\\n", "\n").replace("\\r", "\r");
        assertThat(content).contains(utf16("智选报价云 报价单"));
        assertThat(content).contains(utf16("Q202612060001"));
        assertThat(content).contains(utf16("某应急支队"));
        assertThat(content).contains(utf16("商品名称"));
        assertThat(content).contains(utf16("体技能考核管理系统"));
        assertThat(content).contains(utf16("500.00"));
        assertThat(content).contains(utf16("475.00"));
        assertThat(content).contains(utf16("536.75"));
        assertThat(content).contains(utf16("2026-12-31"));
    }

    @Test
    void shouldEncodeFilenameWithCustomerName() {
        ResponseEntity<byte[]> response = exportService.respond(detail(), "excel");

        String disposition = response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
        assertThat(disposition).startsWith("attachment; filename*=UTF-8''");
        assertThat(disposition).contains("%E6%9F%90%E5%BA%94%E6%80%A5%E6%94%AF%E9%98%9F");
        assertThat(disposition).endsWith("Q202612060001.xlsx");
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE))
                .isEqualTo("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

        ResponseEntity<byte[]> pdf = exportService.respond(detail(), "PDF");
        assertThat(pdf.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).endsWith(".pdf");
        assertThat(pdf.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE)).isEqualTo("application/pdf");
    }

    @Test
    void shouldSanitizeIllegalFilenameCharacters() {
        QuotationDetailVO detail = detail();
        detail.setCustomerName("某/支队:一组");

        String disposition = exportService.respond(detail, "pdf")
                .getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
        String filename = java.net.URLDecoder.decode(disposition.split("UTF-8''")[1], StandardCharsets.UTF_8);
        assertThat(filename).isEqualTo("某_支队_一组-Q202612060001.pdf");
    }

    @Test
    void shouldRejectUnknownFormat() {
        assertThatThrownBy(() -> exportService.respond(detail(), "txt"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
    }

    private QuotationDetailVO detail() {
        QuotationDetailVO detail = new QuotationDetailVO();
        detail.setId(100L);
        detail.setQuoteNo("Q202612060001");
        detail.setTitle("某支队体能考核方案");
        detail.setCustomerName("某应急支队");
        detail.setDiscountRate(new BigDecimal("0.950"));
        detail.setTaxRate(new BigDecimal("0.130"));
        detail.setTotalAmount(new BigDecimal("475.00"));
        detail.setFinalAmount(new BigDecimal("536.75"));
        detail.setValidUntil(LocalDate.of(2026, 12, 31));
        QuotationItemVO item = new QuotationItemVO();
        item.setProductId(10L);
        item.setProductName("体技能考核管理系统");
        item.setUnit("套");
        item.setQty(5);
        item.setListPrice(new BigDecimal("100.00"));
        item.setDiscountRate(new BigDecimal("1.000"));
        item.setUnitPrice(new BigDecimal("100.00"));
        item.setSubtotal(new BigDecimal("500.00"));
        detail.setItems(List.of(item));
        return detail;
    }

    private String utf16(String text) {
        return new String(text.getBytes(StandardCharsets.UTF_16BE), StandardCharsets.ISO_8859_1);
    }
}
