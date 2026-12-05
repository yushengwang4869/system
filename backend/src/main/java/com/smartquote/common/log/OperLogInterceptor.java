package com.smartquote.common.log;

import com.smartquote.common.exception.BizException;
import com.smartquote.common.web.ClientIpUtil;
import com.smartquote.module.system.entity.SysOperationLog;
import com.smartquote.module.system.mapper.SysOperationLogMapper;
import com.smartquote.security.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 操作日志拦截器：记录模块、动作、IP、耗时与结果码。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperLogInterceptor implements HandlerInterceptor {

    private static final String ATTR_START = OperLogInterceptor.class.getName() + ".start";
    private static final String ATTR_ANNOTATION = OperLogInterceptor.class.getName() + ".annotation";
    private static final int PARAMS_MAX_LENGTH = 2000;

    private final SysOperationLogMapper sysOperationLogMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod handlerMethod) {
            OperLog annotation = handlerMethod.getMethodAnnotation(OperLog.class);
            if (annotation != null) {
                request.setAttribute(ATTR_START, System.currentTimeMillis());
                request.setAttribute(ATTR_ANNOTATION, annotation);
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        Object attribute = request.getAttribute(ATTR_ANNOTATION);
        if (!(attribute instanceof OperLog annotation)) {
            return;
        }
        try {
            Object start = request.getAttribute(ATTR_START);
            long costMs = start instanceof Long startTime ? System.currentTimeMillis() - startTime : 0L;

            SysOperationLog operationLog = new SysOperationLog();
            operationLog.setUserId(UserContext.currentUserId());
            operationLog.setUsername(UserContext.get() == null ? null : UserContext.get().username());
            operationLog.setModule(annotation.module());
            operationLog.setAction(annotation.action());
            operationLog.setMethod(request.getMethod());
            operationLog.setPath(request.getRequestURI());
            operationLog.setParams(truncate(request.getQueryString()));
            operationLog.setIp(ClientIpUtil.resolve(request));
            operationLog.setCostMs((int) costMs);
            operationLog.setResultCode(resolveResultCode(ex));
            sysOperationLogMapper.insert(operationLog);
        } catch (Exception logException) {
            log.warn("写入操作日志失败", logException);
        }
    }

    private int resolveResultCode(Exception ex) {
        if (ex == null) {
            return 1;
        }
        if (ex instanceof BizException bizException) {
            return bizException.getErrorCode().getCode();
        }
        return 50001;
    }

    private String truncate(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.length() <= PARAMS_MAX_LENGTH ? value : value.substring(0, PARAMS_MAX_LENGTH);
    }
}
