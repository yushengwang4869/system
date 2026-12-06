package com.smartquote.module.product.service;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.alibaba.excel.write.style.column.LongestMatchColumnWidthStyleStrategy;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.product.dto.ProductSaveReq;
import com.smartquote.module.product.entity.ProductCategory;
import com.smartquote.module.product.mapper.ProductCategoryMapper;
import com.smartquote.module.product.mapper.ProductMapper;
import com.smartquote.module.product.vo.ImportErrorVO;
import com.smartquote.module.product.vo.ImportResultVO;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 商品 Excel 导入与模板下载。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductImportService {

    public static final List<String> HEADERS = List.of(
            "商品编码*", "商品名称*", "分类名称*", "单位", "基础价*",
            "成本价", "最小购买量", "最大购买量", "卖点标签", "描述", "状态");

    private static final Set<String> EXCEL_EXTENSIONS = Set.of("xlsx", "xls");
    private static final int MAX_ROWS = 1000;
    private static final String DEFAULT_UNIT = "套";

    private static final int COL_CODE = 0;
    private static final int COL_NAME = 1;
    private static final int COL_CATEGORY = 2;
    private static final int COL_UNIT = 3;
    private static final int COL_BASE_PRICE = 4;
    private static final int COL_COST_PRICE = 5;
    private static final int COL_MIN_QTY = 6;
    private static final int COL_MAX_QTY = 7;
    private static final int COL_TAGS = 8;
    private static final int COL_DESCRIPTION = 9;
    private static final int COL_STATUS = 10;

    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;
    private final ProductService productService;

    @Transactional(rollbackFor = Exception.class)
    public ImportResultVO importProducts(MultipartFile file) {
        List<ExcelRow> rows = readRows(file);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "导入文件没有数据行");
        }
        if (rows.size() > MAX_ROWS) {
            throw new BizException(ErrorCode.PARAM_INVALID, "单次最多导入 " + MAX_ROWS + " 条");
        }

        Map<String, List<Long>> categoryIndex = loadCategoryIndex();
        Set<String> existingCodes = loadExistingCodes(rows);
        Set<String> fileCodes = new HashSet<>();
        List<ImportErrorVO> errors = new ArrayList<>();
        List<ProductSaveReq> validRequests = new ArrayList<>();

        for (ExcelRow row : rows) {
            ProductSaveReq request = new ProductSaveReq();
            List<ImportErrorVO> rowErrors = new ArrayList<>();
            validateRow(row, categoryIndex, existingCodes, fileCodes, request, rowErrors);
            if (rowErrors.isEmpty()) {
                validRequests.add(request);
            } else {
                errors.addAll(rowErrors);
            }
        }

        if (!errors.isEmpty()) {
            return ImportResultVO.failed(rows.size(), errors);
        }
        try {
            validRequests.forEach(productService::create);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.DUPLICATE, "商品编码已存在，导入已取消");
        }
        return ImportResultVO.success(validRequests.size());
    }

    public void writeTemplate(HttpServletResponse response) {
        String fileName = URLEncoder.encode("商品导入模板.xlsx", StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition",
                "attachment;filename=product-import-template.xlsx;filename*=UTF-8''" + fileName);
        List<List<String>> head = HEADERS.stream().map(List::of).toList();
        try {
            EasyExcel.write(response.getOutputStream())
                    .head(head)
                    .sheet("商品导入模板")
                    .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                    .doWrite(List.of());
        } catch (IOException ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "模板下载失败");
        }
    }

    private List<ExcelRow> readRows(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "上传文件不能为空");
        }
        String originalName = StringUtils.cleanPath(
                String.valueOf(file.getOriginalFilename()));
        int dotIndex = originalName.lastIndexOf('.');
        String extension = dotIndex < 0 ? "" : originalName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
        if (!EXCEL_EXTENSIONS.contains(extension)) {
            throw new BizException(ErrorCode.FILE_TYPE_UNSUPPORTED, "仅支持 xlsx/xls 文件");
        }

        List<ExcelRow> rows = new ArrayList<>();
        try (var inputStream = file.getInputStream()) {
            EasyExcel.read(inputStream)
                    .sheet(0)
                    .headRowNumber(1)
                    .registerReadListener(new AnalysisEventListener<Map<Integer, String>>() {
                        @Override
                        public void invoke(Map<Integer, String> data, AnalysisContext context) {
                            int rowNum = context.readRowHolder().getRowIndex() + 1;
                            Map<Integer, String> cells = new LinkedHashMap<>(data);
                            if (cells.values().stream().allMatch(value -> !StringUtils.hasText(value))) {
                                return;
                            }
                            rows.add(new ExcelRow(rowNum, cells));
                        }

                        @Override
                        public void doAfterAllAnalysed(AnalysisContext context) {
                        }
                    })
                    .doRead();
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("解析商品导入文件失败", ex);
            throw new BizException(ErrorCode.PARAM_INVALID, "Excel 解析失败，请使用下载的模板填写");
        }
        return rows;
    }

    private Map<String, List<Long>> loadCategoryIndex() {
        Map<String, List<Long>> index = new HashMap<>();
        for (ProductCategory category : categoryMapper.selectList(Wrappers.<ProductCategory>lambdaQuery())) {
            index.computeIfAbsent(category.getName(), key -> new ArrayList<>()).add(category.getId());
        }
        return index;
    }

    private Set<String> loadExistingCodes(List<ExcelRow> rows) {
        List<String> codes = rows.stream()
                .map(row -> value(row.cells(), COL_CODE))
                .filter(StringUtils::hasText)
                .distinct()
                .toList();
        if (codes.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(productMapper.selectCodesIncludingDeleted(codes));
    }

    private void validateRow(ExcelRow row, Map<String, List<Long>> categoryIndex,
                             Set<String> existingCodes, Set<String> fileCodes,
                             ProductSaveReq request, List<ImportErrorVO> errors) {
        int rowNum = row.rowNum();
        Map<Integer, String> cells = row.cells();

        String code = value(cells, COL_CODE);
        if (!StringUtils.hasText(code)) {
            errors.add(error(rowNum, "商品编码", "不能为空"));
        } else if (code.length() > 64) {
            errors.add(error(rowNum, "商品编码", "长度不能超过 64"));
        } else if (!fileCodes.add(code)) {
            errors.add(error(rowNum, "商品编码", "文件内商品编码重复"));
        } else if (existingCodes.contains(code)) {
            errors.add(error(rowNum, "商品编码", "商品编码已存在"));
        }
        request.setCode(code);

        String name = value(cells, COL_NAME);
        if (!StringUtils.hasText(name)) {
            errors.add(error(rowNum, "商品名称", "不能为空"));
        } else if (name.length() > 128) {
            errors.add(error(rowNum, "商品名称", "长度不能超过 128"));
        }
        request.setName(name);

        String categoryName = value(cells, COL_CATEGORY);
        List<Long> categoryIds = categoryName == null ? null : categoryIndex.get(categoryName);
        if (!StringUtils.hasText(categoryName)) {
            errors.add(error(rowNum, "分类名称", "不能为空"));
        } else if (categoryIds == null) {
            errors.add(error(rowNum, "分类名称", "分类不存在"));
        } else if (categoryIds.size() > 1) {
            errors.add(error(rowNum, "分类名称", "分类名称不唯一，请先在系统中调整分类名称"));
        } else {
            request.setCategoryId(categoryIds.get(0));
        }

        String unit = value(cells, COL_UNIT);
        if (unit != null && unit.length() > 16) {
            errors.add(error(rowNum, "单位", "长度不能超过 16"));
        }
        request.setUnit(StringUtils.hasText(unit) ? unit : DEFAULT_UNIT);

        BigDecimal basePrice = parseDecimal(cells, COL_BASE_PRICE, rowNum, "基础价", true, errors);
        request.setBasePrice(basePrice);
        BigDecimal costPrice = parseDecimal(cells, COL_COST_PRICE, rowNum, "成本价", false, errors);
        request.setCostPrice(costPrice);

        Integer minQty = parseInteger(cells, COL_MIN_QTY, rowNum, "最小购买量", errors);
        Integer maxQty = parseInteger(cells, COL_MAX_QTY, rowNum, "最大购买量", errors);
        if (minQty != null && minQty < 1) {
            errors.add(error(rowNum, "最小购买量", "必须大于 0"));
            minQty = null;
        }
        if (maxQty != null && maxQty < 1) {
            errors.add(error(rowNum, "最大购买量", "必须大于 0"));
            maxQty = null;
        }
        if (minQty != null && maxQty != null && maxQty < minQty) {
            errors.add(error(rowNum, "最大购买量", "不能小于最小购买量"));
        }
        request.setMinQty(minQty == null ? 1 : minQty);
        request.setMaxQty(maxQty);

        String tags = value(cells, COL_TAGS);
        if (tags != null && tags.length() > 255) {
            errors.add(error(rowNum, "卖点标签", "长度不能超过 255"));
        }
        request.setTags(tags);
        request.setDescription(value(cells, COL_DESCRIPTION));
        request.setStatus(parseStatus(value(cells, COL_STATUS), rowNum, errors));
    }

    private BigDecimal parseDecimal(Map<Integer, String> cells, int column, int rowNum,
                                    String field, boolean required, List<ImportErrorVO> errors) {
        String text = value(cells, column);
        if (!StringUtils.hasText(text)) {
            if (required) {
                errors.add(error(rowNum, field, "不能为空"));
            }
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(text);
            if (value.signum() < 0) {
                errors.add(error(rowNum, field, "不能小于 0"));
                return null;
            }
            if (value.stripTrailingZeros().scale() > 2) {
                errors.add(error(rowNum, field, "最多保留 2 位小数"));
                return null;
            }
            return value.setScale(2, java.math.RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            errors.add(error(rowNum, field, "必须为数字"));
            return null;
        }
    }

    private Integer parseInteger(Map<Integer, String> cells, int column, int rowNum,
                                 String field, List<ImportErrorVO> errors) {
        String text = value(cells, column);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            return new BigDecimal(text).stripTrailingZeros().intValueExact();
        } catch (NumberFormatException | ArithmeticException ex) {
            errors.add(error(rowNum, field, "必须为整数"));
            return null;
        }
    }

    private Integer parseStatus(String text, int rowNum, List<ImportErrorVO> errors) {
        if (!StringUtils.hasText(text) || "上架".equals(text) || "1".equals(text)) {
            return 1;
        }
        if ("下架".equals(text) || "0".equals(text)) {
            return 0;
        }
        errors.add(error(rowNum, "状态", "只能填写 上架/下架 或 1/0"));
        return 1;
    }

    private String value(Map<Integer, String> cells, int column) {
        String value = cells.get(column);
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private ImportErrorVO error(int rowNum, String field, String message) {
        return new ImportErrorVO(rowNum, field, message);
    }

    private record ExcelRow(int rowNum, Map<Integer, String> cells) {
    }
}
