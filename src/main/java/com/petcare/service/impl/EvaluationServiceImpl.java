package com.petcare.service.impl;

import com.petcare.common.BizException;
import com.petcare.common.OrderStateMachine;
import com.petcare.dto.EvaluationDTO;
import com.petcare.entity.Evaluation;
import com.petcare.entity.ServiceOrder;
import com.petcare.enums.OrderStatus;
import com.petcare.mapper.EvaluationMapper;
import com.petcare.mapper.ServiceOrderMapper;
import com.petcare.service.EvaluationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EvaluationServiceImpl implements EvaluationService {

    private final EvaluationMapper evaluationMapper;
    private final ServiceOrderMapper orderMapper;

    public EvaluationServiceImpl(EvaluationMapper evaluationMapper,
                                 ServiceOrderMapper orderMapper) {
        this.evaluationMapper = evaluationMapper;
        this.orderMapper = orderMapper;
    }

    @Override
    @Transactional
    public Evaluation evaluate(EvaluationDTO dto) {
        ServiceOrder order = orderMapper.selectById(dto.getOrderId());
        if (order == null) throw new BizException("订单不存在");
        if (!OrderStatus.COMPLETED.name().equals(order.getStatus())) {
            throw new BizException("只有已完成订单可评价");
        }
        if (dto.getAttitudeScore() < 1 || dto.getAttitudeScore() > 5
                || dto.getCompletionScore() < 1 || dto.getCompletionScore() > 5) {
            throw new BizException("星级需在1-5之间");
        }

        Evaluation e = new Evaluation();
        e.setOrderId(dto.getOrderId());
        e.setOwnerId(dto.getOwnerId());
        e.setSitterId(dto.getSitterId());
        e.setContent(dto.getContent());
        e.setAttitudeScore(dto.getAttitudeScore());
        e.setCompletionScore(dto.getCompletionScore());
        evaluationMapper.insert(e);

        OrderStateMachine.transition(order, OrderStatus.EVALUATED);
        orderMapper.updateById(order);
        return e;
    }
}