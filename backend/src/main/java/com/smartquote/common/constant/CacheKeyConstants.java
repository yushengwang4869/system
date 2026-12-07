package com.smartquote.common.constant;

/**
 * Redis 缓存 Key 前缀，与 schema.md 第 6.6 节保持一致。
 */
public final class CacheKeyConstants {

    public static final String AUTH_TOKEN_BLACKLIST = "auth:token:blacklist:";
    public static final String AUTH_CAPTCHA = "auth:captcha:";
    public static final String RATE_LOGIN = "rate:login:";
    public static final String DASHBOARD_OVERVIEW = "dashboard:overview:";
    public static final String DASHBOARD_TREND = "dashboard:trend:";
    public static final String DASHBOARD_MY_SUMMARY = "dashboard:my-summary:";
    public static final String DASHBOARD_CATEGORY = "dashboard:category:";
    public static final String DASHBOARD_RANKING = "dashboard:ranking:";

    private CacheKeyConstants() {
    }
}
