package com.smartquote.module.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.smartquote.module.system.entity.SysDict;
import com.smartquote.module.system.mapper.SysDictMapper;
import com.smartquote.module.system.vo.DictItemVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 字典查询服务。
 */
@Service
@RequiredArgsConstructor
public class DictService {

    private static final int ENABLED = 1;

    private final SysDictMapper sysDictMapper;

    public Map<String, List<DictItemVO>> map(String types) {
        List<String> typeList = StringUtils.hasText(types)
                ? Arrays.stream(types.split(",")).map(String::trim).filter(StringUtils::hasText).toList()
                : List.of();

        List<SysDict> dicts = sysDictMapper.selectList(Wrappers.<SysDict>lambdaQuery()
                .in(!typeList.isEmpty(), SysDict::getDictType, typeList)
                .eq(SysDict::getStatus, ENABLED)
                .orderByAsc(SysDict::getDictType)
                .orderByAsc(SysDict::getSort));

        Map<String, List<DictItemVO>> result = new LinkedHashMap<>();
        for (SysDict dict : dicts) {
            DictItemVO item = new DictItemVO();
            item.setKey(dict.getDictKey());
            item.setLabel(dict.getDictLabel());
            item.setSort(dict.getSort());
            result.computeIfAbsent(dict.getDictType(), key -> new java.util.ArrayList<>()).add(item);
        }
        return result;
    }
}
