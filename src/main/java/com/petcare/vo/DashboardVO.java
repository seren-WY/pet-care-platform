package com.petcare.vo;

import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
public class DashboardVO {
    private Map<String, Long> orderStatusCount;       // 订单状态分布
    private Map<String, Long> exceptionLevelCount;    // 异常等级占比
    private List<Integer> scoreDistribution;          // 可信度分数分布（分段）
    private Long totalOrders;
    private Long completedOrders;
    private Long lowScoreOrders;
    private Long l2Exceptions;
    private Long l3Exceptions;
}