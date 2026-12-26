package com.petcare.service;

import com.petcare.entity.ServiceOrder;
import lombok.RequiredArgsConstructor;
import java.time.LocalDateTime;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CredentialLifecycle {
    private final JdbcTemplate db;

    @Scheduled(fixedDelay = 30000)
    public void reconcile() {
        db.update("""
                UPDATE access_credential c JOIN service_order o ON o.id=c.order_id
                SET c.status='EXPIRED'
                WHERE c.status<>'EXPIRED' AND (o.status='CANCELLED'
                   OR (c.expire_time IS NOT NULL AND c.expire_time<=NOW()))
                """);
        db.update("""
                UPDATE access_credential c JOIN service_order o ON o.id=c.order_id
                SET c.status='ACTIVE'
                WHERE c.status='PENDING' AND c.effective_time<=NOW()
                   AND (c.expire_time IS NULL OR c.expire_time>NOW())
                   AND o.status IN ('CREDENTIAL_ACTIVE','IN_SERVICE')
                """);
    }

    private static final Set<String> VERIFIED = Set.of(
            "CREDENTIAL_ACTIVE", "IN_SERVICE", "REPORT_PENDING", "REPORT_DISPUTED", "COMPLETED", "EVALUATED");

    public record Window(String status, LocalDateTime from, LocalDateTime until) {
        public boolean available() {
            return "ACTIVE".equals(status) || "USED".equals(status);
        }
    }

    public Window window(ServiceOrder order, LocalDateTime now) {
        var result = db.query("""
                SELECT c.status, c.effective_time, c.expire_time, r.checkout_time, t.min_duration
                FROM access_credential c
                JOIN service_order o ON o.id=c.order_id
                JOIN service_type t ON t.id=o.service_type_id
                LEFT JOIN service_record r ON r.order_id=o.id
                WHERE c.order_id=?
                """, (row, index) -> resolve(order, now, row.getString(1),
                row.getObject(2,LocalDateTime.class), row.getObject(3,LocalDateTime.class),
                row.getObject(4,LocalDateTime.class), row.getInt(5)), order.getId());
        return result.isEmpty() ? new Window("EXPIRED", null, null) : result.get(0);
    }

    static Window resolve(ServiceOrder order, LocalDateTime now, String stored, LocalDateTime effective,
                          LocalDateTime expires, LocalDateTime checkout, int minimum) {
        LocalDateTime from = order.getAppointmentTime().minusMinutes(30);
        if (effective != null && effective.isAfter(from)) from = effective;
        LocalDateTime until = expires;
        if (checkout != null) {
            if (until == null || checkout.plusMinutes(30).isBefore(until)) until = checkout.plusMinutes(30);
        } else if ("CREDENTIAL_ACTIVE".equals(order.getStatus())) {
            var limit = order.getAppointmentTime().plusMinutes(minimum + 30L);
            if (until == null || limit.isBefore(until)) until = limit;
        }
        if ("CANCELLED".equals(order.getStatus()) || "EXPIRED".equals(stored)
                || (until != null && !now.isBefore(until))) return new Window("EXPIRED", from, until);
        if (!VERIFIED.contains(order.getStatus()) || effective == null || now.isBefore(from))
            return new Window("PENDING", from, until);
        if (until == null && !"IN_SERVICE".equals(order.getStatus()))
            return new Window("EXPIRED", from, null);
        return new Window("USED".equals(stored) ? "USED" : "ACTIVE", from, until);
    }
}
