package com.smartquote.module.product.service;

import com.alibaba.excel.EasyExcel;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.product.dto.ProductSaveReq;
import com.smartquote.module.product.entity.ProductCategory;
import com.smartquote.module.product.mapper.ProductCategoryMapper;
import com.smartquote.module.product.mapper.ProductMapper;
import com.smartquote.module.product.vo.ImportErrorVO;
import com.smartquote.module.product.vo.ImportResultVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductImportServiceTest {

    private static final String CATEGORY_NAME = "软件系统";

    @Mock
    private ProductMapper productMapper;

    @Mock
    private ProductCategoryMapper categoryMapper;

    @Mock
    private ProductService productService;

    private ProductImportService importService;

    @BeforeEach
    void setUp() {
        importService = new ProductImportService(productMapper, categoryMapper, productService);
    }

    @Test
    void shouldImportOneHundredRows() {
        stubCategories();
        when(productService.create(any(ProductSaveReq.class))).thenReturn(1L);
        when(productMapper.selectCodesIncludingDeleted(any())).thenReturn(List.of());
        List<List<Object>> rows = new ArrayList<>();
        for (int i = 1; i <= 100; i++) {
            rows.add(List.of("P-IMP-" + i, "商品" + i, CATEGORY_NAME, "套", 100, 50,
                    1, 10, "标签", "描述", "上架"));
        }

        ImportResultVO result = importService.importProducts(excelFile(rows));

        assertThat(result.getTotal()).isEqualTo(100);
        assertThat(result.getSuccessCount()).isEqualTo(100);
        assertThat(result.getErrors()).isEmpty();

        ArgumentCaptor<ProductSaveReq> captor = ArgumentCaptor.forClass(ProductSaveReq.class);
        verify(productService, times(100)).create(captor.capture());
        ProductSaveReq first = captor.getAllValues().get(0);
        assertThat(first.getCode()).isEqualTo("P-IMP-1");
        assertThat(first.getCategoryId()).isEqualTo(1L);
        assertThat(first.getBasePrice()).isEqualByComparingTo("100.00");
        assertThat(first.getStatus()).isEqualTo(1);
    }

    @Test
    void shouldRejectWholeBatchWhenAnyRowInvalid() {
        stubCategories();
        when(productMapper.selectCodesIncludingDeleted(any())).thenReturn(List.of());
        List<List<Object>> rows = List.of(
                List.of("P-OK-1", "正常商品", CATEGORY_NAME, "套", 100, 50, 1, 10, "", "", "上架"),
                List.of("P-BAD-1", "", CATEGORY_NAME, "套", 100, 50, 1, 10, "", "", "上架"));

        ImportResultVO result = importService.importProducts(excelFile(rows));

        assertThat(result.getTotal()).isEqualTo(2);
        assertThat(result.getSuccessCount()).isZero();
        assertThat(result.getErrors()).extracting(ImportErrorVO::getRowNum).containsExactly(3);
        assertThat(result.getErrors().get(0).getField()).isEqualTo("商品名称");
        verify(productService, never()).create(any());
    }

    @Test
    void shouldReportDuplicateCodeInsideFile() {
        stubCategories();
        when(productMapper.selectCodesIncludingDeleted(any())).thenReturn(List.of());
        List<List<Object>> rows = List.of(
                validRow("P-DUP-1"),
                validRow("P-DUP-1"));

        ImportResultVO result = importService.importProducts(excelFile(rows));

        assertThat(result.getSuccessCount()).isZero();
        assertThat(result.getErrors()).singleElement().satisfies(error -> {
            assertThat(error.getRowNum()).isEqualTo(3);
            assertThat(error.getField()).isEqualTo("商品编码");
            assertThat(error.getMessage()).contains("重复");
        });
        verify(productService, never()).create(any());
    }

    @Test
    void shouldReportExistingCodeOnRepeatedImport() {
        stubCategories();
        when(productMapper.selectCodesIncludingDeleted(any())).thenReturn(List.of("P-EXIST-1"));
        List<List<Object>> rows = List.of(validRow("P-EXIST-1"));

        ImportResultVO result = importService.importProducts(excelFile(rows));

        assertThat(result.getSuccessCount()).isZero();
        assertThat(result.getErrors()).singleElement().satisfies(error -> {
            assertThat(error.getRowNum()).isEqualTo(2);
            assertThat(error.getMessage()).isEqualTo("商品编码已存在");
        });
    }

    @Test
    void shouldReportUnknownCategory() {
        stubCategories();
        when(productMapper.selectCodesIncludingDeleted(any())).thenReturn(List.of());
        List<List<Object>> rows = List.of(
                List.of("P-CAT-1", "商品", "不存在的分类", "套", 100, 50, 1, 10, "", "", "上架"));

        ImportResultVO result = importService.importProducts(excelFile(rows));

        assertThat(result.getErrors()).singleElement()
                .satisfies(error -> assertThat(error.getField()).isEqualTo("分类名称"));
    }

    @Test
    void shouldReportInvalidPriceAndStatus() {
        stubCategories();
        when(productMapper.selectCodesIncludingDeleted(any())).thenReturn(List.of());
        List<List<Object>> rows = List.of(
                List.of("P-BAD-2", "商品", CATEGORY_NAME, "套", "abc", 50, 1, 10, "", "", "在售"));

        ImportResultVO result = importService.importProducts(excelFile(rows));

        assertThat(result.getErrors()).extracting(ImportErrorVO::getField)
                .containsExactlyInAnyOrder("基础价", "状态");
    }

    @Test
    void shouldRejectNonExcelFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "products.csv", "text/csv", new byte[]{1, 2});

        assertThatThrownBy(() -> importService.importProducts(file))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FILE_TYPE_UNSUPPORTED));
    }

    @Test
    void shouldRejectEmptyFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "products.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                new byte[0]);

        assertThatThrownBy(() -> importService.importProducts(file))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
    }

    @Test
    void shouldWriteTemplateWithExpectedHeaders() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        importService.writeTemplate(response);

        assertThat(response.getContentType())
                .startsWith("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        assertThat(response.getHeader("Content-Disposition")).contains("filename*=UTF-8''");

        List<Map<Integer, String>> rows = new ArrayList<>();
        EasyExcel.read(new ByteArrayInputStream(response.getContentAsByteArray()))
                .sheet(0)
                .headRowNumber(0)
                .registerReadListener(new com.alibaba.excel.event.AnalysisEventListener<Map<Integer, String>>() {
                    @Override
                    public void invoke(Map<Integer, String> data, com.alibaba.excel.context.AnalysisContext context) {
                        rows.add(new java.util.LinkedHashMap<>(data));
                    }

                    @Override
                    public void doAfterAllAnalysed(com.alibaba.excel.context.AnalysisContext context) {
                    }
                })
                .doRead();

        assertThat(rows).hasSize(1);
        assertThat(new ArrayList<>(rows.get(0).values()))
                .containsExactlyElementsOf(ProductImportService.HEADERS);
    }

    private List<Object> validRow(String code) {
        return List.of(code, "商品" + code, CATEGORY_NAME, "套", 100, 50, 1, 10, "", "", "上架");
    }

    private void stubCategories() {
        ProductCategory category = new ProductCategory();
        category.setId(1L);
        category.setName(CATEGORY_NAME);
        when(categoryMapper.selectList(any())).thenReturn(List.of(category));
    }

    private MockMultipartFile excelFile(List<List<Object>> rows) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<List<String>> head = ProductImportService.HEADERS.stream().map(List::of).toList();
        EasyExcel.write(out).head(head).sheet("商品").doWrite(rows);
        return new MockMultipartFile("file", "products.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", out.toByteArray());
    }
}
