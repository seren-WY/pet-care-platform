package com.petcare.service.impl;

import com.petcare.config.CurrentUser;
import com.petcare.service.StatsService;
import com.petcare.vo.DashboardVO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {
    private final JdbcTemplate db;
    private Map<String,Long> counts(String sql) {
        Map<String,Long> data = new LinkedHashMap<>();
        db.query(sql, rs -> { data.put(rs.getString(1),rs.getLong(2)); });
        return data;
    }

    public DashboardVO overview() {
        CurrentUser.role("ADMIN");
        var vo = new DashboardVO();
        var states = counts("SELECT status,COUNT(*) FROM service_order GROUP BY status");
        var levels = counts("SELECT level,COUNT(*) FROM exception_report WHERE level IN ('L1','L2','L3') GROUP BY level");
        vo.setOrderStatusCount(states);
        vo.setTotalOrders(states.values().stream().mapToLong(Long::longValue).sum());
        vo.setCompletedOrders(states.getOrDefault("COMPLETED",0L)+states.getOrDefault("EVALUATED",0L));
        vo.setExceptionLevelCount(levels);
        vo.setL2Exceptions(levels.getOrDefault("L2",0L));
        vo.setL3Exceptions(levels.getOrDefault("L3",0L));
        var buckets = new ArrayList<>(Collections.nCopies(10,0));
        db.query("SELECT LEAST(score DIV 10,9),COUNT(*) FROM service_check_record WHERE score IS NOT NULL GROUP BY 1",
                rs -> { buckets.set(rs.getInt(1),rs.getInt(2)); });
        vo.setScoreDistribution(buckets);
        vo.setLowScoreOrders(db.queryForObject("SELECT COUNT(*) FROM service_check_record WHERE low_score_flag=1",Long.class));
        vo.setAvgScore(db.queryForObject("SELECT ROUND(AVG(score),1) FROM service_check_record",Double.class));
        vo.setAvgAttitude(db.queryForObject("SELECT ROUND(AVG(attitude_score),2) FROM evaluation",Double.class));
        vo.setAvgCompletion(db.queryForObject("SELECT ROUND(AVG(completion_score),2) FROM evaluation",Double.class));
        vo.setDailyOrders(counts("SELECT DATE(create_time),COUNT(*) FROM service_order GROUP BY 1 ORDER BY 1"));
        vo.setDailyLow(counts("""
            SELECT DATE(o.create_time),COUNT(*) FROM service_order o JOIN service_report r ON r.order_id=o.id
            JOIN service_check_record c ON c.report_id=r.id WHERE c.low_score_flag=1 GROUP BY 1 ORDER BY 1
            """));
        vo.setAvgL3ResponseTime(db.queryForObject("""
            SELECT ROUND(AVG(TIMESTAMPDIFF(SECOND,e.create_time,a.started_at))/60,2)
            FROM exception_report e JOIN exception_intervention a ON a.exception_id=e.id WHERE e.level='L3'
            """,Double.class));
        vo.setAvgConfirmTime(db.queryForObject("""
            SELECT ROUND(AVG(TIMESTAMPDIFF(SECOND,r.create_time,c.confirmed_at))/60,2)
            FROM service_report r JOIN report_confirmation c ON c.order_id=r.order_id
            """,Double.class));
        return vo;
    }
}
