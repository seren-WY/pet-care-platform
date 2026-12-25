package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.petcare.common.BizException;
import com.petcare.common.OrderStateMachine;
import com.petcare.dto.ReportConfirmDTO;
import com.petcare.dto.ServiceRecordDTO;
import com.petcare.entity.*;
import com.petcare.enums.OrderStatus;
import com.petcare.mapper.*;
import com.petcare.service.ReportService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportServiceImpl implements ReportService {

    private final ServiceReportMapper reportMapper;
    private final ServiceCheckRecordMapper checkMapper;
    private final ServiceOrderMapper orderMapper;
    private final ServiceRecordMapper recordMapper;
    private final ServiceTypeMapper typeMapper;

    public ReportServiceImpl(ServiceReportMapper reportMapper,
                             ServiceCheckRecordMapper checkMapper,
                             ServiceOrderMapper orderMapper,
                             ServiceRecordMapper recordMapper,
                             ServiceTypeMapper typeMapper) {
        this.reportMapper = reportMapper;
        this.checkMapper = checkMapper;
        this.orderMapper = orderMapper;
        this.recordMapper = recordMapper;
        this.typeMapper = typeMapper;
    }

    @Override
    @Transactional
    public ServiceReport generateAndCheck(ServiceRecordDTO dto) {
        ServiceRecord record = recordMapper.selectOne(new LambdaQueryWrapper<ServiceRecord>()
                .eq(ServiceRecord::getOrderId, dto.getOrderId()));
        if (record == null) throw new BizException("服务记录不存在");

        ServiceReport report = new ServiceReport();
        report.setServiceRecordId(record.getId());
        report.setOrderId(dto.getOrderId());
        report.setPhotoCount(dto.getPhotoCount() == null ? 0 : dto.getPhotoCount());
        report.setChecklistJson(dto.getChecklistJson());
        report.setRemark(dto.getRemark());
        report.setExceptionFlag(0);
        reportMapper.insert(report);

        // 规则校验
        boolean photoPass = report.getPhotoCount() >= 3;
        boolean timePass = record.getCheckinTime() != null;
        ServiceOrder order = orderMapper.selectById(dto.getOrderId());
        ServiceType type = typeMapper.selectById(order.getServiceTypeId());
        int minDuration = type != null && type.getMinDuration() != null ? type.getMinDuration() : 20;
        boolean durationPass = record.getDuration() != null && record.getDuration() >= minDuration;
        boolean checklistPass = report.getChecklistJson() != null && report.getChecklistJson().contains("true");

        int score = (photoPass ? 25 : 0) + (timePass ? 25 : 0)
                + (durationPass ? 25 : 0) + (checklistPass ? 25 : 0);

        ServiceCheckRecord cr = new ServiceCheckRecord();
        cr.setReportId(report.getId());
        cr.setPhotoPass(photoPass ? 1 : 0);
        cr.setTimePass(timePass ? 1 : 0);
        cr.setDurationPass(durationPass ? 1 : 0);
        cr.setChecklistPass(checklistPass ? 1 : 0);
        cr.setScore(score);
        cr.setLowScoreFlag(score < 60 ? 1 : 0);
        checkMapper.insert(cr);

        return report;
    }

    @Override
    public ServiceReport getByOrder(Long orderId) {
        ServiceReport r = reportMapper.selectOne(new LambdaQueryWrapper<ServiceReport>()
                .eq(ServiceReport::getOrderId, orderId));
        if (r == null) throw new BizException("报告不存在");
        return r;
    }

    @Override
    @Transactional
    public void confirm(ReportConfirmDTO dto) {
        ServiceOrder order = orderMapper.selectById(dto.getOrderId());
        if (order == null) throw new BizException("订单不存在");
        if (!OrderStatus.REPORT_PENDING.name().equals(order.getStatus())) {
            throw new BizException("当前状态不能确认报告");
        }
        if (Boolean.TRUE.equals(dto.getConfirm())) {
            OrderStateMachine.transition(order, OrderStatus.COMPLETED);
            orderMapper.updateById(order);
        } else {
            throw new BizException("宠主提出异议，请走异常/纠纷处理");
        }
    }
}