package com.smartquote.module.auth.vo;

import com.smartquote.module.system.vo.UserVO;
import lombok.Getter;
import lombok.Setter;

/**
 * 登录响应。
 */
@Getter
@Setter
public class LoginVO {

    private String token;
    private long expiresIn;
    private UserVO user;
}
