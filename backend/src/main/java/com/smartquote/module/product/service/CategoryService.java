package com.smartquote.module.product.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.product.dto.CategorySaveReq;
import com.smartquote.module.product.entity.Product;
import com.smartquote.module.product.entity.ProductCategory;
import com.smartquote.module.product.mapper.ProductCategoryMapper;
import com.smartquote.module.product.mapper.ProductMapper;
import com.smartquote.module.product.vo.CategoryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 商品分类树管理服务。
 */
@Service
@RequiredArgsConstructor
public class CategoryService {

    private static final long ROOT_PARENT_ID = 0L;
    private static final int ENABLED = 1;

    private final ProductCategoryMapper categoryMapper;
    private final ProductMapper productMapper;

    public List<CategoryVO> tree() {
        List<ProductCategory> categories = categoryMapper.selectList(Wrappers.<ProductCategory>lambdaQuery()
                .orderByAsc(ProductCategory::getSort)
                .orderByAsc(ProductCategory::getId));
        Map<Long, CategoryVO> nodeMap = new HashMap<>();
        for (ProductCategory category : categories) {
            nodeMap.put(category.getId(), toVO(category));
        }

        List<CategoryVO> roots = new ArrayList<>();
        for (ProductCategory category : categories) {
            CategoryVO node = nodeMap.get(category.getId());
            if (category.getParentId() == ROOT_PARENT_ID) {
                roots.add(node);
                continue;
            }
            CategoryVO parent = nodeMap.get(category.getParentId());
            if (parent != null) {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    @Transactional
    public Long create(CategorySaveReq request) {
        ensureValidParent(null, request.getParentId());
        ensureNameAvailable(request.getParentId(), request.getName(), null);

        ProductCategory category = new ProductCategory();
        category.setParentId(request.getParentId());
        category.setName(request.getName());
        category.setSort(request.getSort() == null ? 0 : request.getSort());
        category.setStatus(request.getStatus() == null ? ENABLED : request.getStatus());
        try {
            categoryMapper.insert(category);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.DUPLICATE, "同级分类名称已存在");
        }
        return category.getId();
    }

    @Transactional
    public void update(Long id, CategorySaveReq request) {
        ProductCategory category = requireCategory(id);
        ensureValidParent(id, request.getParentId());
        ensureNameAvailable(request.getParentId(), request.getName(), id);

        category.setParentId(request.getParentId());
        category.setName(request.getName());
        category.setSort(request.getSort() == null ? 0 : request.getSort());
        if (request.getStatus() != null) {
            category.setStatus(request.getStatus());
        }
        try {
            categoryMapper.updateById(category);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.DUPLICATE, "同级分类名称已存在");
        }
    }

    @Transactional
    public void delete(Long id) {
        requireCategory(id);
        Long childCount = categoryMapper.selectCount(Wrappers.<ProductCategory>lambdaQuery()
                .eq(ProductCategory::getParentId, id));
        if (childCount != null && childCount > 0) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "请先删除子分类");
        }
        Long productCount = productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                .eq(Product::getCategoryId, id));
        if (productCount != null && productCount > 0) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "分类下有商品，无法删除");
        }
        categoryMapper.deleteById(id);
    }

    private ProductCategory requireCategory(Long id) {
        ProductCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品分类不存在");
        }
        return category;
    }

    private void ensureValidParent(Long id, Long parentId) {
        if (parentId == ROOT_PARENT_ID) {
            return;
        }
        Set<Long> visited = new HashSet<>();
        Long currentId = parentId;
        while (currentId != ROOT_PARENT_ID) {
            if (currentId.equals(id)) {
                throw new BizException(ErrorCode.PARAM_INVALID, "不能将分类移动到自身或子分类下");
            }
            if (!visited.add(currentId)) {
                throw new BizException(ErrorCode.PARAM_INVALID, "分类层级异常");
            }
            ProductCategory parent = categoryMapper.selectById(currentId);
            if (parent == null) {
                throw new BizException(ErrorCode.PARAM_INVALID, "父级分类不存在");
            }
            currentId = parent.getParentId();
        }
    }

    private void ensureNameAvailable(Long parentId, String name, Long excludeId) {
        Long count = categoryMapper.selectCount(Wrappers.<ProductCategory>lambdaQuery()
                .eq(ProductCategory::getParentId, parentId)
                .eq(ProductCategory::getName, name)
                .ne(excludeId != null, ProductCategory::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "同级分类名称已存在");
        }
    }

    private CategoryVO toVO(ProductCategory category) {
        CategoryVO vo = new CategoryVO();
        vo.setId(category.getId());
        vo.setParentId(category.getParentId());
        vo.setName(category.getName());
        vo.setSort(category.getSort());
        vo.setStatus(category.getStatus());
        return vo;
    }
}
