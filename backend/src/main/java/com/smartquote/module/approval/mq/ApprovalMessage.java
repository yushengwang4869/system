package com.smartquote.module.approval.mq;

/**
 * 审批延迟消息载荷，与 schema 6.9 事件契约一致。
 */
public record ApprovalMessage(Long taskId, Long flowId, String deadline) {
}
