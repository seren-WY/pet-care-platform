package com.petcare.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.petcare.common.OrderStateMachine;
import com.petcare.entity.*;
import com.petcare.enums.OrderStatus;
import com.petcare.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import static com.petcare.common.Rules.require;

@Service
@RequiredArgsConstructor
public class OrderWorkflow {
    private final ServiceOrderMapper orders;
    private final JdbcTemplate db;

    // 所有写操作在同一事务中先锁订单，再更新关联记录，避免并发重复接单或审核。
    public ServiceOrder lock(Long id) {
        ServiceOrder o = orders.selectOne(new QueryWrapper<ServiceOrder>().eq("id", id).last("FOR UPDATE"));
        require(o != null, "订单不存在");
        return o;
    }
    public void requireNoApplication(Long id) {
        require(db.queryForList("SELECT id FROM cancel_apply WHERE order_id=? AND status='PENDING' FOR UPDATE",id).isEmpty(),
                "取消或退单正在审核，请等待审核结果");
    }
    public void move(ServiceOrder order, OrderStatus next) {
        OrderStateMachine.transition(order, next);
        orders.updateById(order);
        if (next == OrderStatus.CANCELLED) {
            db.update("UPDATE access_credential SET status='EXPIRED',expire_time=NOW() WHERE order_id=?",order.getId());
            db.update("UPDATE service_record SET status='CANCELLED',checkout_time=NOW() WHERE order_id=? AND status='ONGOING'",order.getId());
        }
    }
    public static boolean eligible(User u) {
        return u != null && "SITTER".equals(u.getRole()) && Integer.valueOf(1).equals(u.getRealNameStatus())
                && Integer.valueOf(1).equals(u.getAuditStatus());
    }

    public void notifyOwner(ServiceOrder order, String kind, String message) {
        db.update("INSERT INTO order_notice(user_id,order_id,kind,message) VALUES(?,?,?,?)",
                order.getOwnerId(),order.getId(),kind,message);
    }

    public void notifyAdmins(ServiceOrder order, String level, String message) {
        db.update("""
            INSERT INTO order_notice(user_id,order_id,kind,message)
            SELECT id,?,?,? FROM `user` WHERE role='ADMIN'
            """, order.getId(),level,message);
    }

    public Long reissue(ServiceOrder original) {
        db.update("""
            INSERT INTO service_order(owner_id,service_type_id,pet_id,status,appointment_time,access_method,amount,settle_status)
            SELECT owner_id,service_type_id,pet_id,'PENDING_ACCEPT',GREATEST(appointment_time,NOW()),access_method,amount,0
            FROM service_order WHERE id=?
            """,original.getId());
        Long id = db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        db.update("INSERT INTO order_reissue(original_id,replacement_id) VALUES(?,?)",original.getId(),id);
        int copied = db.update("""
            INSERT INTO health_snapshot(order_id,pet_id,mental_state,skin_wound,vomit_diarrhea,medication_record)
            SELECT ?,pet_id,mental_state,skin_wound,vomit_diarrhea,medication_record FROM health_snapshot WHERE order_id=?
            """,id,original.getId());
        require(copied==1,"原订单缺少健康快照，无法重新派单");
        if ("PASSWORD".equals(original.getAccessMethod())) {
            db.update("""
                INSERT INTO access_credential(order_id,credential_str,status,effective_time)
                SELECT id,?,'PENDING',DATE_SUB(appointment_time, INTERVAL 30 MINUTE) FROM service_order WHERE id=?
                """,java.util.UUID.randomUUID().toString().substring(0,8),id);
        }
        db.update("INSERT INTO order_notice(user_id,order_id,kind,message) VALUES(?,?,'REISSUE',?)",
                original.getOwnerId(),id,"原订单 #"+original.getId()+" 已重新发布，等待接单");
        return id;
    }
}
