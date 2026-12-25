package com.petcare.service.impl;

import com.petcare.common.BizException;
import com.petcare.common.OrderStateMachine;
import com.petcare.dto.HandoverCheckDTO;
import com.petcare.entity.AccessCredential;
import com.petcare.entity.ServiceOrder;
import com.petcare.enums.CredentialStatus;
import com.petcare.enums.OrderStatus;
import com.petcare.mapper.AccessCredentialMapper;
import com.petcare.mapper.ServiceOrderMapper;
import com.petcare.service.HandoverService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class HandoverServiceImpl implements HandoverService {

    private final ServiceOrderMapper orderMapper;
    private final AccessCredentialMapper credentialMapper;

    public HandoverServiceImpl(ServiceOrderMapper orderMapper,
                               AccessCredentialMapper credentialMapper) {
        this.orderMapper = orderMapper;
        this.credentialMapper = credentialMapper;
    }

    @Override
    @Transactional
    public void handoverCheck(HandoverCheckDTO dto) {
        ServiceOrder o = orderMapper.selectById(dto.getOrderId());
        if (o == null) throw new BizException("订单不存在");
        if (!OrderStatus.ACCEPTED.name().equals(o.getStatus())) {
            throw new BizException("当前状态不能交接核验");
        }

        // 核验 → 待交接核验 → 凭证已生效
        OrderStateMachine.transition(o, OrderStatus.PENDING_HANDOVER);
        OrderStateMachine.transition(o, OrderStatus.CREDENTIAL_ACTIVE);
        orderMapper.updateById(o);

        // 凭证生效
        AccessCredential ac = credentialMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<AccessCredential>()
                        .eq(AccessCredential::getOrderId, o.getId()));
        if (ac != null) {
            ac.setStatus(CredentialStatus.ACTIVE.name());
            ac.setEffectiveTime(LocalDateTime.now().minusMinutes(30));
            ac.setExpireTime(LocalDateTime.now().plusMinutes(30));
            credentialMapper.updateById(ac);
        }
    }
}