package com.petcare.service.impl;

import com.petcare.common.BizException;
import com.petcare.common.OrderStateMachine;
import com.petcare.dto.CancelApplyDTO;
import com.petcare.entity.CancelApply;
import com.petcare.entity.ServiceOrder;
import com.petcare.enums.OrderStatus;
import com.petcare.mapper.CancelApplyMapper;
import com.petcare.mapper.ServiceOrderMapper;
import com.petcare.service.CancelApplyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CancelApplyServiceImpl implements CancelApplyService {

    private final CancelApplyMapper applyMapper;
    private final ServiceOrderMapper orderMapper;

    public CancelApplyServiceImpl(CancelApplyMapper applyMapper,
                                  ServiceOrderMapper orderMapper) {
        this.applyMapper = applyMapper;
        this.orderMapper = orderMapper;
    }

    @Override
    @Transactional
    public CancelApply apply(CancelApplyDTO dto) {
        ServiceOrder order = orderMapper.selectById(dto.getOrderId());
        if (order == null) throw new BizException("订单不存在");
        if (OrderStatus.PENDING_ACCEPT.name().equals(order.getStatus())) {
            throw new BizException("待接单可直接取消，无需审核");
        }
        if (dto.getReason() == null || dto.getReason().trim().isEmpty()) {
            throw new BizException("必须填写取消/退单原因");
        }

        CancelApply apply = new CancelApply();
        apply.setOrderId(dto.getOrderId());
        apply.setApplyUserId(dto.getApplyUserId());
        apply.setApplyRole(dto.getApplyRole());
        apply.setReason(dto.getReason());
        apply.setStatus("PENDING");
        applyMapper.insert(apply);
        return apply;
    }

    @Override
    @Transactional
    public void audit(Long applyId, Boolean pass, String remark) {
        CancelApply apply = applyMapper.selectById(applyId);
        if (apply == null) throw new BizException("申请不存在");
        if (!"PENDING".equals(apply.getStatus())) {
            throw new BizException("该申请已处理");
        }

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
        applyMapper.updateById(apply);
    }
}