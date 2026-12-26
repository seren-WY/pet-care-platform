package com.petcare.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class VisitTime {
    private final JdbcTemplate db;

    public long activeSeconds(Long id) {
        return db.queryForObject("""
                SELECT COALESCE(MAX(GREATEST(0,
                    TIMESTAMPDIFF(SECOND,r.checkin_time,COALESCE(r.checkout_time,NOW())) -
                    COALESCE((SELECT SUM(GREATEST(0,TIMESTAMPDIFF(SECOND,e.create_time,
                            COALESCE(a.resolved_at,r.checkout_time,NOW()))))
                        FROM exception_report e LEFT JOIN exception_resolution a ON a.exception_id=e.id
                        WHERE e.order_id=r.order_id AND e.level IN ('L2','L3')
                        AND (a.resolved_at IS NOT NULL OR e.status IN ('OPEN','PROCESSING'))),0))),0)
                FROM service_record r WHERE r.order_id=?
                """, Long.class,id);
    }
}
