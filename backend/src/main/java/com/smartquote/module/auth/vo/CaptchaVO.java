package com.smartquote.module.auth.vo;

import lombok.Getter;
import lombok.Setter;

/**
 * 图形验证码响应。
 */
@Getter
@Setter
public class CaptchaVO {

    private String captchaKey;
    private String imageBase64;
}
