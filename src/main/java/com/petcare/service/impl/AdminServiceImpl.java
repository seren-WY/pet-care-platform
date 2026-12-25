package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.petcare.common.BizException;
import com.petcare.common.OrderStateMachine;
import com.petcare.entity.*;
import com.petcare.enums.OrderStatus;
import com.petcare.mapper.*;
import com.petcare.service.AdminService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AdminServiceImpl implements AdminService {

    private final ServiceCheckRecordMapper checkMapper;
    private final ServiceReportMapper reportMapper;
    private final ServiceOrderMapper orderMapper;
    private final ExceptionReportMapper exceptionMapper;
    private final CancelApplyMapper cancelApplyMapper;
    private final UserMapper userMapper;

    public AdminServiceImpl(ServiceCheckRecordMapper checkMapper,
                            ServiceReportMapper reportMapper,
                            ServiceOrderMapper orderMapper,
                            ExceptionReportMapper exceptionMapper,
                            CancelApplyMapper cancelApplyMapper,
                            UserMapper userMapper) {
        this.checkMapper = checkMapper;
        this.reportMapper = reportMapper;
        this.orderMapper = orderMapper;
        this.exceptionMapper = exceptionMapper;
        this.cancelApplyMapper = cancelApplyMapper;
        this.userMapper = userMapper;
    }

    @Override
    public List<ServiceOrder> listLowScoreOrders() {
        List<ServiceCheckRecord> lows = checkMapper.selectList(
                new LambdaQueryWrapper<ServiceCheckRecord>().eq(ServiceCheckRecord::getLowScoreFlag, 1));
        if (lows.isEmpty()) return new ArrayList<>();

        List<Long> reportIds = lows.stream().map(ServiceCheckRecord::getReportId).collect(Collectors.toList());
        List<ServiceReport> reports = reportMapper.selectBatchIds(reportIds);
        List<Long> orderIds = reports.stream().map(ServiceReport::getOrderId).collect(Collectors.toList());
        return orderMapper.selectBatchIds(orderIds);
    }

    @Override
    public List<ExceptionReport> listExceptions() {
        return exceptionMapper.selectList(
                new LambdaQueryWrapper<ExceptionReport>().orderByDesc(ExceptionReport::getCreateTime));
    }

    @Override
    public List<CancelApply> listCancelApplies() {
        return cancelApplyMapper.selectList(
                new LambdaQueryWrapper<CancelApply>().orderByDesc(CancelApply::getCreateTime));
    }

    @Override
    @Transactional
    public void auditCancel(Long applyId, Boolean pass, String remark) {
        CancelApply apply = cancelApplyMapper.selectById(applyId);
        if (apply == null) throw new BizException("申请不存在");
        if (!"PENDING".equals(apply.getStatus())) throw new BizException("已处理");

        ServiceOrder order = orderMapper.selectById(apply.getOrderId());
        if (order == null) throw new BizException("订单不存在");

        apply.setAuditRemark(remark);
        if (Boolean.TRUE.equals(pass)) {
            apply.setStatus("APPROVED");
            OrderStateMachine.transition(order, OrderStatus.CANCELLED);
            orderMapper.updateById(order);
        } else {
            apply.setStatus("REJECTED");
        }
        cancelApplyMapper.updateById(apply);
    }

    @Override
    public void auditUser(Long userId, Integer auditStatus) {
        User u = userMapper.selectById(userId);
        if (u == null) throw new BizException("用户不存在");
        u.setAuditStatus(auditStatus);
        userMapper.updateById(u);
    }
}