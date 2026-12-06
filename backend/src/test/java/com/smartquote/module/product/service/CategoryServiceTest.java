package com.smartquote.module.product.service;

import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.product.dto.CategorySaveReq;
import com.smartquote.module.product.entity.ProductCategory;
import com.smartquote.module.product.mapper.ProductCategoryMapper;
import com.smartquote.module.product.mapper.ProductMapper;
import com.smartquote.module.product.vo.CategoryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private ProductCategoryMapper categoryMapper;

    @Mock
    private ProductMapper productMapper;

    private CategoryService categoryService;

    @BeforeEach
    void setUp() {
        categoryService = new CategoryService(categoryMapper, productMapper);
    }

    @Test
    void shouldBuildCategoryTree() {
        when(categoryMapper.selectList(any())).thenReturn(List.of(
                category(1L, 0L, "软件系统", 1),
                category(2L, 0L, "配套服务", 2),
                category(3L, 1L, "考核软件", 1)));

        List<CategoryVO> tree = categoryService.tree();

        assertThat(tree).hasSize(2);
        assertThat(tree.get(0).getName()).isEqualTo("软件系统");
        assertThat(tree.get(0).getChildren()).extracting(CategoryVO::getName)
                .containsExactly("考核软件");
        assertThat(tree.get(1).getChildren()).isEmpty();
    }

    @Test
    void shouldCreateRootCategory() {
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(categoryMapper.insert(any(ProductCategory.class))).thenAnswer(invocation -> {
            ProductCategory category = invocation.getArgument(0);
            category.setId(9L);
            return 1;
        });

        Long id = categoryService.create(request(0L, "新分类"));

        assertThat(id).isEqualTo(9L);
    }

    @Test
    void shouldRejectDuplicateSiblingName() {
        when(categoryMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> categoryService.create(request(0L, "重复分类")))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
        verify(categoryMapper, never()).insert(any(ProductCategory.class));
    }

    @Test
    void shouldRejectMovingCategoryBelowItself() {
        ProductCategory existing = category(1L, 0L, "根分类", 1);
        ProductCategory child = category(2L, 1L, "子分类", 1);
        when(categoryMapper.selectById(1L)).thenReturn(existing);
        when(categoryMapper.selectById(2L)).thenReturn(child);

        assertThatThrownBy(() -> categoryService.update(1L, request(2L, "根分类")))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
        verify(categoryMapper, never()).updateById(any(ProductCategory.class));
    }

    @Test
    void shouldRejectDeleteWhenChildrenExist() {
        when(categoryMapper.selectById(1L)).thenReturn(category(1L, 0L, "根分类", 1));
        when(categoryMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> categoryService.delete(1L))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT));
        verify(categoryMapper, never()).deleteById(1L);
    }

    @Test
    void shouldRejectDeleteWhenProductsExist() {
        when(categoryMapper.selectById(1L)).thenReturn(category(1L, 0L, "根分类", 1));
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(productMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> categoryService.delete(1L))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                    assertThat(ex.getMessage()).contains("商品");
                });
        verify(categoryMapper, never()).deleteById(1L);
    }

    @Test
    void shouldDeleteEmptyLeafCategory() {
        when(categoryMapper.selectById(3L)).thenReturn(category(3L, 1L, "空分类", 1));
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(productMapper.selectCount(any())).thenReturn(0L);

        categoryService.delete(3L);

        verify(categoryMapper).deleteById(3L);
    }

    private ProductCategory category(Long id, Long parentId, String name, Integer sort) {
        ProductCategory category = new ProductCategory();
        category.setId(id);
        category.setParentId(parentId);
        category.setName(name);
        category.setSort(sort);
        category.setStatus(1);
        return category;
    }

    private CategorySaveReq request(Long parentId, String name) {
        CategorySaveReq request = new CategorySaveReq();
        request.setParentId(parentId);
        request.setName(name);
        request.setSort(1);
        request.setStatus(1);
        return request;
    }
}
