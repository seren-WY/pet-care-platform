package com.petcare.service.impl;

import com.petcare.common.BizException;
import com.petcare.common.OrderStateMachine;
import com.petcare.dto.ExceptionReportDTO;
import com.petcare.entity.ExceptionReport;
import com.petcare.entity.ServiceOrder;
import com.petcare.enums.OrderStatus;
import com.petcare.mapper.ExceptionReportMapper;
import com.petcare.mapper.ServiceOrderMapper;
import com.petcare.service.ExceptionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExceptionServiceImpl implements ExceptionService {

    private final ExceptionReportMapper exceptionMapper;
    private final ServiceOrderMapper orderMapper;

    public ExceptionServiceImpl(ExceptionReportMapper exceptionMapper,
                                ServiceOrderMapper orderMapper) {
        this.exceptionMapper = exceptionMapper;
        this.orderMapper = orderMapper;
    }

    @Override
    @Transactional
    public ExceptionReport report(ExceptionReportDTO dto) {
        ExceptionReport er = new ExceptionReport();
        er.setOrderId(dto.getOrderId());
        er.setSitterId(dto.getSitterId());
        er.setLevel(dto.getLevel());
        er.setDescription(dto.getDescription());
        er.setStatus("OPEN");
        exceptionMapper.insert(er);

        ServiceOrder order = orderMapper.selectById(dto.getOrderId());
        if (order == null) throw new BizException("订单不存在");

        switch (dto.getLevel()) {
            case "L1":
                // 记录即可，订单继续服务中
                break;
            case "L2":
                OrderStateMachine.transition(order, OrderStatus.L2_WAITING_CS);
                orderMapper.updateById(order);
                break;
            case "L3":
                OrderStateMachine.transition(order, OrderStatus.L3_SUSPENDED);
                orderMapper.updateById(order);
                break;
            default:
                throw new BizException("异常等级只能是 L1/L2/L3");
        }
        return er;
    }

    @Override
    @Transactional
    public void handle(Long exceptionId, String result) {
        ExceptionReport er = exceptionMapper.selectById(exceptionId);
        if (er == null) throw new BizException("异常记录不存在");
        er.setStatus("CLOSED");
        er.setHandleResult(result);
        exceptionMapper.updateById(er);

        ServiceOrder order = orderMapper.selectById(er.getOrderId());
        if ("L2".equals(er.getLevel())) {
            OrderStateMachine.transition(order, OrderStatus.IN_SERVICE);
            orderMapper.updateById(order);
        } else if ("L3".equals(er.getLevel())) {
            OrderStateMachine.transition(order, OrderStatus.CANCELLED);
            orderMapper.updateById(order);
        }
    }
}