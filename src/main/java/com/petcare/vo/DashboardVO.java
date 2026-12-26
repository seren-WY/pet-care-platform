package com.petcare.vo;

import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
public class DashboardVO {
    private Map<String, Long> orderStatusCount;
    private Map<String, Long> exceptionLevelCount;
    private List<Integer> scoreDistribution;
    private Long totalOrders;
    private Long completedOrders;
    private Long lowScoreOrders;
    private Long l2Exceptions;
    private Long l3Exceptions;
    private Map<String, Long> dailyOrders;
    private Map<String, Long> dailyLow;
    private Double avgL3ResponseTime;
    private Double avgConfirmTime;
    private Double avgAttitude;
    private Double avgCompletion;
    private Double avgScore;
}
