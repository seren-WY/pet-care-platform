package com.petcare.common;

import com.petcare.entity.ServiceOrder;
import com.petcare.enums.OrderStatus;

import java.util.Map;
import java.util.Set;

public class OrderStateMachine {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.ofEntries(
            Map.entry(OrderStatus.PENDING_ACCEPT, Set.of(OrderStatus.ACCEPTED, OrderStatus.CANCELLED)),
            Map.entry(OrderStatus.ACCEPTED, Set.of(OrderStatus.PENDING_HANDOVER, OrderStatus.CANCELLED)),
            Map.entry(OrderStatus.PENDING_HANDOVER, Set.of(OrderStatus.CREDENTIAL_ACTIVE)),
            Map.entry(OrderStatus.CREDENTIAL_ACTIVE, Set.of(OrderStatus.IN_SERVICE)),
            Map.entry(OrderStatus.IN_SERVICE, Set.of(OrderStatus.REPORT_PENDING, OrderStatus.L2_WAITING_CS, OrderStatus.L3_SUSPENDED)),
            Map.entry(OrderStatus.REPORT_PENDING, Set.of(OrderStatus.COMPLETED)),
            Map.entry(OrderStatus.COMPLETED, Set.of(OrderStatus.EVALUATED)),
            Map.entry(OrderStatus.L2_WAITING_CS, Set.of(OrderStatus.IN_SERVICE, OrderStatus.CANCELLED)),
            Map.entry(OrderStatus.L3_SUSPENDED, Set.of(OrderStatus.CANCELLED, OrderStatus.PENDING_ACCEPT))
    );

    public static void check(OrderStatus current, OrderStatus target) {
        Set<OrderStatus> allowed = ALLOWED.get(current);
        if (allowed == null || !allowed.contains(target)) {
            throw new BizException("非法状态流转: " + current + " -> " + target);
        }
    }

    // 新增：只改内存里的 order.status，不落库；落库由 Service 调 updateById
    public static void transition(ServiceOrder order, OrderStatus target) {
        OrderStatus current = OrderStatus.valueOf(order.getStatus());
        check(current, target);
        order.setStatus(target.name());
    }
}