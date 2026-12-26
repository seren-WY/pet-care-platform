package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.petcare.config.CurrentUser;
import com.petcare.dto.ServiceRecordDTO;
import com.petcare.entity.*;
import com.petcare.mapper.ServiceRecordMapper;
import com.petcare.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import static com.petcare.common.Rules.require;
import static com.petcare.enums.OrderStatus.*;

@Service
@RequiredArgsConstructor
public class ServiceRecordServiceImpl implements ServiceRecordService {
    private final OrderWorkflow workflow;
    private final ServiceRecordMapper records;
    private final ReportService reports;
    private final VisitTime time;
    private final JdbcTemplate db;

    @Transactional
    public ServiceRecord start(Long orderId, Long sitterId) {
        var order = workflow.lock(orderId);
        CurrentUser.sitter(order,sitterId);
        workflow.requireNoApplication(orderId);
        workflow.move(order,IN_SERVICE);
        ServiceRecord record = new ServiceRecord();
        record.setOrderId(orderId);
        record.setSitterId(sitterId);
        record.setCheckinTime(LocalDateTime.now().withNano(0));
        record.setStatus("ONGOING");
        records.insert(record);
        return record;
    }

    @Transactional
    public ServiceRecord finish(ServiceRecordDTO dto) {
        Long id = dto.getOrderId();
        var order = workflow.lock(id);
        CurrentUser.sitter(order,dto.getSitterId());
        workflow.requireNoApplication(id);
        workflow.move(order,REPORT_PENDING);
        ServiceRecord record = records.selectOne(new QueryWrapper<ServiceRecord>().eq("order_id",id));
        require(record!=null && "ONGOING".equals(record.getStatus()),"没有进行中的服务记录");
        record.setCheckoutTime(LocalDateTime.now().withNano(0));
        record.setDuration(Math.toIntExact(time.activeSeconds(id) / 60));
        record.setStatus("FINISHED");
        records.updateById(record);
        db.update("UPDATE access_credential SET expire_time=? WHERE order_id=?",record.getCheckoutTime().plusMinutes(30),id);
        // 服务记录、报告和评分必须同时提交或回滚。
        reports.generateAndCheck(dto);
        return record;
    }
}
