package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.petcare.config.CurrentUser;
import com.petcare.dto.*;
import com.petcare.entity.*;
import com.petcare.mapper.*;
import com.petcare.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;
import static com.petcare.common.Rules.*;
import static com.petcare.enums.OrderStatus.*;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {
    private final ServiceOrderMapper orders;
    private final ServiceRecordMapper records;
    private final ServiceReportMapper reports;
    private final ServiceCheckRecordMapper checks;
    private final ServiceTypeMapper types;
    private final ExceptionReportMapper events;
    private final OrderWorkflow workflow;
    private final Evidence evidence;
    private final JdbcTemplate db;

    private ServiceReport find(Long id) {
        return reports.selectOne(new QueryWrapper<ServiceReport>().eq("order_id",id));
    }
    private ServiceRecord record(Long id) {
        return records.selectOne(new QueryWrapper<ServiceRecord>().eq("order_id",id));
    }

    @Transactional
    public ServiceReport generateAndCheck(ServiceRecordDTO dto) {
        Long id = dto.getOrderId();
        var order = workflow.lock(id);
        CurrentUser.sitter(order,dto.getSitterId());
        var existing = find(id);
        if (existing != null) return details(existing,false);
        require("REPORT_PENDING".equals(order.getStatus()),"仅结束服务后可生成报告");
        var visit = record(id);
        require(visit!=null && "FINISHED".equals(visit.getStatus()),"服务尚未结束");
        var type = types.selectById(order.getServiceTypeId());
        var times = db.queryForList("SELECT uploaded_at FROM service_photo WHERE order_id=? ORDER BY uploaded_at",LocalDateTime.class,id);
        require(!times.isEmpty(),"请先上传服务照片");
        require(dto.getPhotoCount()!=null && dto.getPhotoCount()==times.size(),"照片数量已变化，请重新上传");
        require(dto.getRemark()==null || dto.getRemark().length()<=500,"服务备注最多500字");
        boolean all = Scoring.allChecked(dto.getChecklistJson(),type.getName().contains("遛"));
        var report = new ServiceReport();
        report.setServiceRecordId(visit.getId());
        report.setOrderId(id);
        report.setPhotoCount(times.size());
        report.setChecklistJson(dto.getChecklistJson());
        report.setRemark(dto.getRemark());
        report.setExceptionFlag(events.selectCount(new QueryWrapper<ExceptionReport>().eq("order_id",id)) > 0 ? 1 : 0);
        reports.insert(report);
        var score = Scoring.score(times.size(),order.getAppointmentTime(),visit.getCheckinTime(),
                times.get(0),times.get(times.size()-1),visit.getDuration(),type.getMinDuration(),all);
        score.setReportId(report.getId());
        checks.insert(score);
        workflow.notifyOwner(order,"REPORT","服务报告已送达，请查看并确认");
        return details(report,false);
    }

    private ServiceReport details(ServiceReport report, boolean photos) {
        var visit = records.selectById(report.getServiceRecordId());
        if (visit != null) {
            report.setStartTime(visit.getCheckinTime());
            report.setEndTime(visit.getCheckoutTime());
            report.setDuration(visit.getDuration());
            report.setSitterId(visit.getSitterId());
        }
        if (photos) report.setPhotos(evidence.photos(report.getOrderId()));
        var c = checks.selectOne(new QueryWrapper<ServiceCheckRecord>().eq("report_id",report.getId()));
        if (c!=null) {
            report.setTrustScore(c.getScore());
            report.setLowScoreFlag(c.getLowScoreFlag());
            var rules = new LinkedHashMap<String,Boolean>();
            rules.put("服务照片不少于 3 张",c.getPhotoPass()==1);
            rules.put("签到与照片在预约时间窗内",c.getTimePass()==1);
            rules.put("达到最低服务时长",c.getDurationPass()==1);
            rules.put("必检项全部完成",c.getChecklistPass()==1);
            report.setRules(rules);
        }
        report.setEvents(events.selectList(new QueryWrapper<ExceptionReport>().eq("order_id",report.getOrderId()).ne("level","异议")));
        return report;
    }

    public ServiceReport getByOrder(Long orderId) {
        var order = orders.selectById(orderId);
        require(order != null,"订单不存在");
        CurrentUser.participant(order);
        var report = find(orderId);
        require(report != null,"报告不存在");
        return details(report,true);
    }

    @Transactional
    public void confirm(ReportConfirmDTO dto) {
        var order = workflow.lock(dto.getOrderId());
        CurrentUser.owner(order);
        require("REPORT_PENDING".equals(order.getStatus()) && find(order.getId())!=null,"没有待确认的报告");
        require(dto.getConfirm()!=null,"请选择确认或异议");
        if (dto.getConfirm()) {
            require(dto.getRemark()==null || dto.getRemark().length()<=500,"确认备注最多500字");
            db.update("INSERT INTO report_confirmation(order_id,remark) VALUES(?,?)",order.getId(),dto.getRemark());
            order.setSettleStatus(1);
            workflow.move(order,COMPLETED);
        } else {
            var dispute = new ExceptionReport();
            dispute.setOrderId(order.getId());
            dispute.setSitterId(order.getSitterId());
            dispute.setLevel("异议");
            dispute.setDescription(text(dto.getRemark(),500,"异议说明"));
            dispute.setStatus("OPEN");
            events.insert(dispute);
            workflow.move(order,REPORT_DISPUTED);
        }
    }
}
