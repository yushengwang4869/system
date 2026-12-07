package com.smartquote.module.order.service;

import com.smartquote.module.order.vo.OrderDetailVO;
import com.smartquote.module.order.vo.OrderItemVO;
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
import java.util.Map;

/**
 * 订单 Excel 导出。
 */
@Service
public class OrderExportService {

    private static final String EXCEL_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String[] HEADERS = {"商品名称", "单位", "数量", "成交单价", "小计"};
    private static final Map<String, String> STATUS_LABELS = Map.of(
            "PENDING", "待确认",
            "CONFIRMED", "已确认",
            "SHIPPED", "已发货",
            "COMPLETED", "已完成",
            "CANCELLED", "已取消");

    public ResponseEntity<byte[]> respond(OrderDetailVO detail) {
        byte[] body = exportExcel(detail);
        String filename = sanitize(detail.getCustomerName()) + "-" + detail.getOrderNo() + ".xlsx";
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE))
                .body(body);
    }

    public byte[] exportExcel(OrderDetailVO detail) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("订单");
            CellStyle amountStyle = workbook.createCellStyle();
            amountStyle.setDataFormat(workbook.createDataFormat().getFormat("0.00"));

            int rowIndex = 0;
            rowIndex = metaRow(sheet, rowIndex, "订单号", detail.getOrderNo());
            rowIndex = metaRow(sheet, rowIndex, "客户单位", detail.getCustomerName());
            rowIndex = metaRow(sheet, rowIndex, "报价单号", detail.getQuoteNo());
            rowIndex = metaRow(sheet, rowIndex, "订单状态", statusLabel(detail.getStatus()));
            rowIndex = metaRow(sheet, rowIndex, "创建时间",
                    detail.getCreatedAt() == null ? "-" : detail.getCreatedAt().toString());
            rowIndex = metaRow(sheet, rowIndex, "备注", detail.getRemark() == null ? "-" : detail.getRemark());
            metaRow(sheet, rowIndex++, "", "");

            Row header = sheet.createRow(rowIndex++);
            for (int column = 0; column < HEADERS.length; column++) {
                header.createCell(column).setCellValue(HEADERS[column]);
            }
            for (OrderItemVO item : detail.getItems()) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(item.getProductName());
                row.createCell(1).setCellValue(item.getUnit());
                row.createCell(2).setCellValue(item.getQty());
                amountCell(row, 3, item.getUnitPrice(), amountStyle);
                amountCell(row, 4, item.getSubtotal(), amountStyle);
            }
            metaRow(sheet, rowIndex, "订单金额", detail.getTotalAmount(), amountStyle);
            for (int column = 0; column < HEADERS.length; column++) {
                sheet.setColumnWidth(column, 18 * 256);
            }
            workbook.write(output);
            return output.toByteArray();
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("订单导出失败", ex);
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

    private String statusLabel(String status) {
        return status == null ? "-" : STATUS_LABELS.getOrDefault(status, status);
    }

    private String sanitize(String customerName) {
        String name = customerName == null || customerName.isBlank() ? "客户" : customerName.trim();
        return name.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    /**
     * 金额格式化，便于后续扩展文本导出。
     */
    String amount(BigDecimal value) {
        return value == null ? "0.00" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
