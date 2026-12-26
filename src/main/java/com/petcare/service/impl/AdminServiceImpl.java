package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.petcare.config.CurrentUser;
import com.petcare.entity.*;
import com.petcare.mapper.*;
import com.petcare.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;
import static com.petcare.common.Rules.require;

@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {
    private final org.springframework.jdbc.core.JdbcTemplate db;
    private final OrderService orders;
    private final CancelApplyService applications;
    private final ExceptionReportMapper exceptions;
    private final CancelApplyMapper cancellations;
    private final UserMapper users;

    public List<ServiceOrder> listLowScoreOrders() { return orders.lowScore(); }

    public List<ExceptionReport> listExceptions() {
        CurrentUser.role("ADMIN");
        var list = exceptions.selectList(new QueryWrapper<ExceptionReport>().orderByDesc("create_time","id"));
        var byId = new java.util.HashMap<Long,ExceptionReport>();
        list.forEach(e -> byId.put(e.getId(),e));
        db.query("""
                SELECT e.id,i.admin_id,i.started_at,a.resolved_at FROM exception_report e
                LEFT JOIN exception_intervention i ON e.id=i.exception_id
                LEFT JOIN exception_resolution a ON e.id=a.exception_id
                WHERE i.started_at IS NOT NULL OR a.resolved_at IS NOT NULL
                """, rs -> {
            ExceptionReport event = byId.get(rs.getLong(1));
            if (event != null) {
                event.setHandlerId(rs.getObject(2,Long.class));
                event.setStartedAt(rs.getObject(3,java.time.LocalDateTime.class));
                event.setResolvedAt(rs.getObject(4,java.time.LocalDateTime.class));
            }
        });
        return list;
    }
    public List<CancelApply> listCancelApplies() {
        CurrentUser.role("ADMIN");
        return cancellations.selectList(new QueryWrapper<CancelApply>().orderByDesc("create_time","id"));
    }
    public void auditCancel(Long id, Boolean pass, String remark, boolean reassign) {
        applications.audit(id,pass,remark,reassign);
    }

    public void auditUser(Long userId, Integer auditStatus) {
        CurrentUser.role("ADMIN");
        require(auditStatus != null && auditStatus >= 0 && auditStatus <= 2,"审核状态无效");
        User user = users.selectById(userId);
        require(user != null && !"ADMIN".equals(user.getRole()),"请选择有效用户");
        require(auditStatus != 1 || Integer.valueOf(1).equals(user.getRealNameStatus()),"用户尚未完成实名");
        User change = new User();
        change.setId(userId);
        change.setAuditStatus(auditStatus);
        users.updateById(change);
    }
}
