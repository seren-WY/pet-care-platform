package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.petcare.config.CurrentUser;
import com.petcare.dto.ExceptionReportDTO;
import com.petcare.entity.ExceptionReport;
import com.petcare.entity.ServiceOrder;
import com.petcare.mapper.ExceptionReportMapper;
import com.petcare.service.ExceptionService;
import com.petcare.service.OrderWorkflow;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Set;
import static com.petcare.common.Rules.*;
import static com.petcare.enums.OrderStatus.*;

@Service
@RequiredArgsConstructor
public class ExceptionServiceImpl implements ExceptionService {
    private final ExceptionReportMapper events;
    private final OrderWorkflow workflow;
    private final JdbcTemplate db;

    @Transactional
    public ExceptionReport report(ExceptionReportDTO dto) {
        var order = workflow.lock(dto.getOrderId());
        CurrentUser.sitter(order,dto.getSitterId());
        require("IN_SERVICE".equals(order.getStatus()),"只能在服务中上报异常");
        require(dto.getLevel()!=null && Set.of("L1","L2","L3").contains(dto.getLevel()),"请选择异常等级");
        var e = new ExceptionReport();
        e.setOrderId(order.getId());
        e.setSitterId(dto.getSitterId());
        e.setDescription(text(dto.getDescription(),500,"异常描述"));
        e.setLevel(dto.getLevel());
        e.setStatus("OPEN");
        switch (e.getLevel()) {
            case "L2" -> {
                workflow.move(order,L2_WAITING_CS);
                workflow.notifyAdmins(order,"L2","宠托师上报了中等异常");
            }
            case "L3" -> {
                workflow.move(order,L3_SUSPENDED);
                workflow.notifyAdmins(order,"L3","发生紧急异常，服务已暂停");
                workflow.notifyOwner(order,"L3","发生紧急异常，服务已暂停");
            }
            default -> {
                e.setStatus("CLOSED");
                e.setHandleResult("已记录，继续服务");
            }
        }
        events.insert(e);
        return e;
    }

    private record Incident(ServiceOrder order, ExceptionReport event) {}

    private Incident lock(Long id) {
        CurrentUser.role("ADMIN");
        var ref = events.selectById(id);
        require(ref != null,"异常记录不存在");
        var order = workflow.lock(ref.getOrderId());
        var e = events.selectOne(new QueryWrapper<ExceptionReport>().eq("id",id).last("FOR UPDATE"));
        require(!"CLOSED".equals(e.getStatus()),"已处理，请刷新");
        return new Incident(order,e);
    }

    private void begin(Incident task) {
        var e = task.event();
        if ("PROCESSING".equals(e.getStatus())) return;
        require("OPEN".equals(e.getStatus()),"当前无法介入");
        if (!"CANCELLED".equals(task.order().getStatus())) {
            if ("L2".equals(e.getLevel())) workflow.move(task.order(),L2_PROCESSING);
            if ("L3".equals(e.getLevel())) workflow.move(task.order(),L3_PROCESSING);
        }
        db.update("INSERT INTO exception_intervention(exception_id,admin_id) VALUES(?,?)",
                e.getId(),CurrentUser.get().getId());
        e.setStatus("PROCESSING");
        events.updateById(e);
    }

    @Transactional
    public void intervene(Long id) {
        begin(lock(id));
    }

    @Transactional
    public void handle(Long id, String result, String action) {
        var task = lock(id);
        var order = task.order();
        var e = task.event();
        String note = text(result,500,"处理结果");
        if ("OPEN".equals(e.getStatus())) begin(task);
        if (!"CANCELLED".equals(order.getStatus())) {
            require(action.isEmpty() || ("L2".equals(e.getLevel()) && Set.of("RESUME","CLOSE").contains(action))
                    || ("L3".equals(e.getLevel()) && Set.of("CLOSE","REASSIGN").contains(action)), "请选择适用的处理方式");
            switch(e.getLevel()) {
                case "L2" -> {
                    if ("CLOSE".equals(action)) workflow.requireNoApplication(order.getId());
                    workflow.move(order,"CLOSE".equals(action) ? CANCELLED : IN_SERVICE);
                }
                case "L3" -> {
                    workflow.requireNoApplication(order.getId());
                    workflow.move(order,CANCELLED);
                    if ("REASSIGN".equals(action)) workflow.reissue(order);
                    else workflow.notifyOwner(order,"CLOSED","紧急异常已处理，订单已关闭");
                }
                case "异议" -> {
                    workflow.move(order,REPORT_PENDING);
                    workflow.notifyOwner(order,"REPORT","报告异议已处理，请查看处理意见并确认报告");
                }
            }
        }
        e.setHandleResult(note);
        e.setStatus("CLOSED");
        events.updateById(e);
        db.update("INSERT INTO exception_resolution(exception_id,admin_id) VALUES(?,?)",id,CurrentUser.get().getId());
    }
}
