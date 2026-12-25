package com.petcare.enums;

public enum OrderStatus {
    PENDING_ACCEPT,     // 待接单
    ACCEPTED,           // 已接单
    PENDING_HANDOVER,   // 待交接核验
    CREDENTIAL_ACTIVE,  // 凭证已生效
    IN_SERVICE,         // 服务中
    REPORT_PENDING,     // 报告待确认
    COMPLETED,          // 已完成
    EVALUATED,          // 已评价
    CANCELLED,          // 已取消
    L2_WAITING_CS,      // 异常待客服介入
    L3_SUSPENDED        // 订单挂起
}