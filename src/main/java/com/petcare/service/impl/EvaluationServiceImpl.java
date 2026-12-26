package com.petcare.service.impl;

import com.petcare.common.BizException;
import com.petcare.config.CurrentUser;
import com.petcare.service.OrderWorkflow;

import static com.petcare.common.Rules.*;
import com.petcare.dto.EvaluationDTO;
import com.petcare.entity.Evaluation;
import com.petcare.entity.ServiceOrder;
import com.petcare.enums.OrderStatus;
import com.petcare.mapper.EvaluationMapper;
import com.petcare.service.EvaluationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EvaluationServiceImpl implements EvaluationService {

    private final EvaluationMapper evaluationMapper;
    private final OrderWorkflow workflow;

    public EvaluationServiceImpl(EvaluationMapper evaluationMapper,
                                 OrderWorkflow workflow) {
        this.evaluationMapper = evaluationMapper;
        this.workflow = workflow;
    }

    @Override
    @Transactional
    public Evaluation evaluate(EvaluationDTO dto) {
        ServiceOrder order = workflow.lock(dto.getOrderId());
        CurrentUser.owner(order);
        CurrentUser.self(dto.getOwnerId());
        require(order.getSitterId().equals(dto.getSitterId()), "宠托师不匹配");
        dto.setContent(text(dto.getContent(),500,"评价内容"));
        require(dto.getAttitudeScore()!=null && dto.getCompletionScore()!=null,"请完成两项评分");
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

        workflow.move(order, OrderStatus.EVALUATED);
        return e;
    }
}
