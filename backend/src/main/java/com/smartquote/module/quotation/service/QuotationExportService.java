package com.smartquote.module.quotation.service;

import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.quotation.vo.QuotationDetailVO;
import com.smartquote.module.quotation.vo.QuotationItemVO;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 报价单导出：Excel（POI）与 PDF（OpenPDF，内置中文字体）。
 */
@Service
public class QuotationExportService {

    private static final String EXCEL_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String[] HEADERS = {"商品名称", "单位", "数量", "阶梯价", "行折扣", "折后单价", "小计"};

    public ResponseEntity<byte[]> respond(QuotationDetailVO detail, String format) {
        String normalized = format == null ? "" : format.trim().toLowerCase();
        byte[] body;
        String extension;
        String contentType;
        switch (normalized) {
            case "excel" -> {
                body = exportExcel(detail);
                extension = ".xlsx";
                contentType = EXCEL_CONTENT_TYPE;
            }
            case "pdf" -> {
                body = exportPdf(detail);
                extension = ".pdf";
                contentType = MediaType.APPLICATION_PDF_VALUE;
            }
            default -> throw new BizException(ErrorCode.PARAM_INVALID, "导出格式仅支持 excel 或 pdf");
        }

        String filename = sanitize(detail.getCustomerName()) + "-" + detail.getQuoteNo() + extension;
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(MediaType.parseMediaType(contentType))
                .body(body);
    }

    public byte[] exportExcel(QuotationDetailVO detail) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("报价单");
            CellStyle amountStyle = workbook.createCellStyle();
            amountStyle.setDataFormat(workbook.createDataFormat().getFormat("0.00"));
            CellStyle rateStyle = workbook.createCellStyle();
            rateStyle.setDataFormat(workbook.createDataFormat().getFormat("0.000"));

            int rowIndex = 0;
            rowIndex = metaRow(sheet, rowIndex, "报价单号", detail.getQuoteNo());
            rowIndex = metaRow(sheet, rowIndex, "方案名称", detail.getTitle());
            rowIndex = metaRow(sheet, rowIndex, "客户单位", detail.getCustomerName());
            rowIndex = metaRow(sheet, rowIndex, "有效期", text(detail.getValidUntil()));
            metaRow(sheet, rowIndex++, "", "");
            rowIndex = metaRow(sheet, rowIndex, "整单折扣", detail.getDiscountRate(), rateStyle);
            metaRow(sheet, rowIndex++, "税率", detail.getTaxRate(), rateStyle);

            Row header = sheet.createRow(rowIndex++);
            for (int column = 0; column < HEADERS.length; column++) {
                header.createCell(column).setCellValue(HEADERS[column]);
            }
            for (QuotationItemVO item : detail.getItems()) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(item.getProductName());
                row.createCell(1).setCellValue(item.getUnit());
                row.createCell(2).setCellValue(item.getQty());
                amountCell(row, 3, item.getListPrice(), amountStyle);
                amountCell(row, 4, item.getDiscountRate(), rateStyle);
                amountCell(row, 5, item.getUnitPrice(), amountStyle);
                amountCell(row, 6, item.getSubtotal(), amountStyle);
            }
            metaRow(sheet, rowIndex++, "未税金额", detail.getTotalAmount(), amountStyle);
            metaRow(sheet, rowIndex, "含税总价", detail.getFinalAmount(), amountStyle);
            for (int column = 0; column < HEADERS.length; column++) {
                sheet.setColumnWidth(column, 16 * 256);
            }
            workbook.write(output);
            return output.toByteArray();
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Excel 导出失败", ex);
        }
    }

    public byte[] exportPdf(QuotationDetailVO detail) {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4.rotate());
            PdfWriter.getInstance(document, output);
            document.open();

            BaseFont baseFont = BaseFont.createFont("STSong-Light", "UniGB-UCS2-H", BaseFont.NOT_EMBEDDED);
            Font titleFont = new Font(baseFont, 18, Font.BOLD);
            Font textFont = new Font(baseFont, 10);

            Paragraph title = new Paragraph("智选报价云 报价单", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(16f);
            document.add(title);
            document.add(new Paragraph("报价单号：" + detail.getQuoteNo(), textFont));
            document.add(new Paragraph("方案名称：" + detail.getTitle(), textFont));
            document.add(new Paragraph("客户单位：" + detail.getCustomerName(), textFont));
            Paragraph validUntil = new Paragraph("有效期：" + text(detail.getValidUntil()), textFont);
            validUntil.setSpacingAfter(10f);
            document.add(validUntil);

            PdfPTable table = new PdfPTable(HEADERS.length);
            table.setWidthPercentage(100f);
            for (String header : HEADERS) {
                table.addCell(new PdfPCell(new Phrase(header, textFont)));
            }
            for (QuotationItemVO item : detail.getItems()) {
                table.addCell(new Phrase(item.getProductName(), textFont));
                table.addCell(new Phrase(item.getUnit(), textFont));
                table.addCell(new Phrase(String.valueOf(item.getQty()), textFont));
                table.addCell(new Phrase(amount(item.getListPrice()), textFont));
                table.addCell(new Phrase(rate(item.getDiscountRate()), textFont));
                table.addCell(new Phrase(amount(item.getUnitPrice()), textFont));
                table.addCell(new Phrase(amount(item.getSubtotal()), textFont));
            }
            document.add(table);

            document.add(new Paragraph("整单折扣：" + rate(detail.getDiscountRate())
                    + "    税率：" + rate(detail.getTaxRate()), textFont));
            document.add(new Paragraph("未税金额：" + amount(detail.getTotalAmount()), textFont));
            Paragraph finalAmount = new Paragraph("含税总价：" + amount(detail.getFinalAmount()), textFont);
            finalAmount.setSpacingBefore(4f);
            document.add(finalAmount);
            document.close();
            return output.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("PDF 导出失败", ex);
        }
    }

    private int metaRow(Sheet sheet, int rowIndex, String label, String value) {
        Row row = sheet.createRow(rowIndex);
        row.createCell(0).setCellValue(label);
        row.createCell(1).setCellValue(value == null ? "" : value);
        return rowIndex + 1;
    }

    private int metaRow(Sheet sheet, int rowIndex, String label, BigDecimal value, CellStyle style) {
        Row row = sheet.createRow(rowIndex);
        row.createCell(0).setCellValue(label);
        Cell cell = row.createCell(1);
        cell.setCellValue(value == null ? 0d : value.doubleValue());
        cell.setCellStyle(style);
        return rowIndex + 1;
    }

    private void amountCell(Row row, int column, BigDecimal value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value == null ? 0d : value.doubleValue());
        cell.setCellStyle(style);
    }

    private String amount(BigDecimal value) {
        return value == null ? "0.00" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String rate(BigDecimal value) {
        return value == null ? "0.000" : value.setScale(3, RoundingMode.HALF_UP).toPlainString();
    }

    private String text(Object value) {
        return value == null ? "-" : value.toString();
    }

    private String sanitize(String customerName) {
        String name = customerName == null || customerName.isBlank() ? "客户" : customerName.trim();
        return name.replaceAll("[\\\\/:*?\"<>|]", "_");
    }
}
