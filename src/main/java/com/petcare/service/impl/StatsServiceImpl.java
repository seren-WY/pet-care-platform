package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.petcare.entity.*;
import com.petcare.enums.OrderStatus;
import com.petcare.mapper.*;
import com.petcare.service.StatsService;
import com.petcare.vo.DashboardVO;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class StatsServiceImpl implements StatsService {

    private final ServiceOrderMapper orderMapper;
    private final ExceptionReportMapper exceptionMapper;
    private final ServiceCheckRecordMapper checkMapper;

    public StatsServiceImpl(ServiceOrderMapper orderMapper,
                            ExceptionReportMapper exceptionMapper,
                            ServiceCheckRecordMapper checkMapper) {
        this.orderMapper = orderMapper;
        this.exceptionMapper = exceptionMapper;
        this.checkMapper = checkMapper;
    }

    @Override
    public DashboardVO overview() {
        DashboardVO vo = new DashboardVO();

        List<ServiceOrder> orders = orderMapper.selectList(null);
        vo.setTotalOrders((long) orders.size());

        Map<String, Long> statusCount = orders.stream()
                .collect(Collectors.groupingBy(ServiceOrder::getStatus, Collectors.counting()));
        vo.setOrderStatusCount(statusCount);

        long completed = orders.stream()
                .filter(o -> OrderStatus.COMPLETED.name().equals(o.getStatus())
                        || OrderStatus.EVALUATED.name().equals(o.getStatus()))
                .count();
        vo.setCompletedOrders(completed);

        List<ExceptionReport> exceptions = exceptionMapper.selectList(null);
        Map<String, Long> exCount = exceptions.stream()
                .collect(Collectors.groupingBy(ExceptionReport::getLevel, Collectors.counting()));
        vo.setExceptionLevelCount(exCount);
        vo.setL2Exceptions(exCount.getOrDefault("L2", 0L));
        vo.setL3Exceptions(exCount.getOrDefault("L3", 0L));

        List<ServiceCheckRecord> checks = checkMapper.selectList(null);
        long low = checks.stream().filter(c -> c.getLowScoreFlag() != null && c.getLowScoreFlag() == 1).count();
        vo.setLowScoreOrders(low);

        // 0-100 分数分布，按 10 分一段
        int[] buckets = new int[10];
        for (ServiceCheckRecord c : checks) {
            int score = c.getScore() == null ? 0 : c.getScore();
            int idx = Math.min(score / 10, 9);
            buckets[idx]++;
        }
        List<Integer> dist = Arrays.stream(buckets).boxed().collect(Collectors.toList());
        vo.setScoreDistribution(dist);

        return vo;
    }
}