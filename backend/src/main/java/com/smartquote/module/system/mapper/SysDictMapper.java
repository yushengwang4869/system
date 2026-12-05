package com.smartquote.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartquote.module.system.entity.SysDict;
import org.apache.ibatis.annotations.Mapper;

/**
 * 字典数据访问。
 */
@Mapper
public interface SysDictMapper extends BaseMapper<SysDict> {
}
