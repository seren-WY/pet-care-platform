package com.petcare.service.impl;

import com.petcare.config.CurrentUser;
import com.petcare.dto.HandoverCheckDTO;
import com.petcare.entity.ServiceOrder;
import com.petcare.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Map;
import static com.petcare.common.Rules.*;
import static com.petcare.enums.OrderStatus.*;

@Service
@RequiredArgsConstructor
public class HandoverServiceImpl implements HandoverService {
    private final OrderWorkflow workflow;
    private final JdbcTemplate db;
    private final Evidence evidence;
    private final CredentialLifecycle credentialsState;

    @Transactional
    public void handoverCheck(HandoverCheckDTO dto) {
        ServiceOrder o = workflow.lock(dto.getOrderId());
        CurrentUser.sitter(o,dto.getSitterId());
        workflow.requireNoApplication(o.getId());
        require("ACCEPTED".equals(o.getStatus()) || "PENDING_HANDOVER".equals(o.getStatus()),"当前状态不能核验");
        boolean different = "DIFFERENT".equals(dto.getCheckResult()) || "DIFF".equals(dto.getCheckResult());
        require("SAME".equals(dto.getCheckResult()) || different, "请选择核验结果");
        String note = different ? text(dto.getDiffDescription(),500,"差异说明") : "";
        db.update("INSERT INTO handover_check(order_id,sitter_id,check_result,diff_description,photo) VALUES(?,?,?,?,?)",
                o.getId(),o.getSitterId(),dto.getCheckResult(),note,evidence.handover(dto.getPhotoUrl()));
        if ("ACCEPTED".equals(o.getStatus())) workflow.move(o,PENDING_HANDOVER);
        if (different) {
            workflow.move(o,HANDOVER_DIFF);
            workflow.notifyOwner(o,"HANDOVER","交接核验有差异，请查看照片并确认");
        }
        else ready(o);
    }

    @Transactional
    public void confirm(Long orderId, Long ownerId) {
        ServiceOrder o = workflow.lock(orderId);
        CurrentUser.self(ownerId);
        CurrentUser.owner(o);
        workflow.requireNoApplication(orderId);
        require("HANDOVER_DIFF".equals(o.getStatus()),"没有待确认的交接差异");
        db.update("UPDATE handover_check SET confirmed_at=NOW() WHERE order_id=?",orderId);
        ready(o);
    }

    private void ready(ServiceOrder o) {
        workflow.move(o,CREDENTIAL_ACTIVE);
        var from = o.getAppointmentTime().minusMinutes(30);
        db.update("UPDATE access_credential SET status=?,effective_time=?,expire_time=NULL WHERE order_id=?",
                from.isAfter(LocalDateTime.now()) ? "PENDING" : "ACTIVE",from,o.getId());
    }

    @Transactional
    public Map<String,Object> view(Long orderId) {
        ServiceOrder o = workflow.lock(orderId);
        CurrentUser.sitter(o,CurrentUser.get().getId());
        workflow.requireNoApplication(orderId);
        require("PASSWORD".equals(o.getAccessMethod()), "当前订单没有临时密码");
        var now = LocalDateTime.now().withNano(0);
        var window = credentialsState.window(o, now);
        require(window.available(), "当前凭证不可用，请刷新订单并核对服务时间");
        var to = window.until() == null ? now.plusSeconds(30) : window.until();
        var values = db.queryForList("""
                SELECT credential_str FROM access_credential WHERE order_id=?
                AND status IN ('PENDING','ACTIVE','USED') AND effective_time<=NOW()
                AND (expire_time IS NULL OR expire_time>NOW()) FOR UPDATE
                """,
                String.class,orderId);
        require(!values.isEmpty(),"凭证未生效或已撤销");
        db.update("UPDATE access_credential SET status='USED' WHERE order_id=?",orderId);
        db.update("INSERT INTO credential_view_log(order_id,sitter_id) VALUES(?,?)",orderId,o.getSitterId());
        return Map.of("code",values.get(0),"validFrom",window.from(),"validUntil",to,"serverTime",now);
    }
}
