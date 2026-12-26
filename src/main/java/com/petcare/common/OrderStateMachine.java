package com.petcare.common;

import com.petcare.entity.ServiceOrder;
import com.petcare.enums.OrderStatus;

import java.util.Map;
import java.util.Set;

public class OrderStateMachine {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.ofEntries(
            Map.entry(OrderStatus.PENDING_ACCEPT, Set.of(OrderStatus.ACCEPTED, OrderStatus.CANCELLED)),
            Map.entry(OrderStatus.ACCEPTED, Set.of(OrderStatus.PENDING_HANDOVER, OrderStatus.CANCELLED)),
            Map.entry(OrderStatus.PENDING_HANDOVER, Set.of(OrderStatus.CREDENTIAL_ACTIVE, OrderStatus.HANDOVER_DIFF, OrderStatus.CANCELLED)),
            Map.entry(OrderStatus.HANDOVER_DIFF, Set.of(OrderStatus.CREDENTIAL_ACTIVE, OrderStatus.CANCELLED)),
            Map.entry(OrderStatus.CREDENTIAL_ACTIVE, Set.of(OrderStatus.IN_SERVICE, OrderStatus.CANCELLED)),
            Map.entry(OrderStatus.IN_SERVICE, Set.of(OrderStatus.CANCELLED, OrderStatus.REPORT_PENDING, OrderStatus.L2_WAITING_CS, OrderStatus.L3_SUSPENDED)),
            Map.entry(OrderStatus.REPORT_PENDING, Set.of(OrderStatus.COMPLETED, OrderStatus.REPORT_DISPUTED)),
            Map.entry(OrderStatus.REPORT_DISPUTED, Set.of(OrderStatus.REPORT_PENDING)),
            Map.entry(OrderStatus.COMPLETED, Set.of(OrderStatus.EVALUATED)),
            Map.entry(OrderStatus.L2_WAITING_CS, Set.of(OrderStatus.L2_PROCESSING, OrderStatus.CANCELLED)),
            Map.entry(OrderStatus.L2_PROCESSING, Set.of(OrderStatus.IN_SERVICE, OrderStatus.CANCELLED)),
            Map.entry(OrderStatus.L3_SUSPENDED, Set.of(OrderStatus.L3_PROCESSING, OrderStatus.CANCELLED)),
            Map.entry(OrderStatus.L3_PROCESSING, Set.of(OrderStatus.CANCELLED))
    );

    public static void check(OrderStatus current, OrderStatus target) {
        Set<OrderStatus> allowed = ALLOWED.get(current);
        if (allowed == null || !allowed.contains(target)) {
            throw new BizException("非法状态流转: " + current + " -> " + target);
        }
    }

    public static void transition(ServiceOrder order, OrderStatus target) {
        OrderStatus current = OrderStatus.valueOf(order.getStatus());
        check(current, target);
        order.setStatus(target.name());
    }
}
