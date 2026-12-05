package com.smartquote.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartquote.module.system.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户数据访问。
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
}
