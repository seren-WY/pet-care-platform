package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.petcare.common.BizException;
import com.petcare.common.OrderStateMachine;
import com.petcare.dto.OrderCreateDTO;
import com.petcare.entity.*;
import com.petcare.enums.CredentialStatus;
import com.petcare.enums.OrderStatus;
import com.petcare.mapper.*;
import com.petcare.service.OrderService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class OrderServiceImpl implements OrderService {

    private final ServiceOrderMapper orderMapper;
    private final HealthSnapshotMapper healthMapper;
    private final AccessCredentialMapper credentialMapper;

    public OrderServiceImpl(ServiceOrderMapper orderMapper,
                            HealthSnapshotMapper healthMapper,
                            AccessCredentialMapper credentialMapper) {
        this.orderMapper = orderMapper;
        this.healthMapper = healthMapper;
        this.credentialMapper = credentialMapper;
    }

    @Override
    @Transactional
    public ServiceOrder create(OrderCreateDTO dto) {
        ServiceOrder o = new ServiceOrder();
        o.setOwnerId(dto.getOwnerId());
        o.setServiceTypeId(dto.getServiceTypeId());
        o.setPetId(dto.getPetId());
        o.setAppointmentTime(dto.getAppointmentTime());
        o.setAccessMethod(dto.getAccessMethod());
        o.setAmount(dto.getAmount());
        o.setStatus(OrderStatus.PENDING_ACCEPT.name());
        o.setSettleStatus(0);
        orderMapper.insert(o);

        HealthSnapshot hs = new HealthSnapshot();
        hs.setOrderId(o.getId());
        hs.setPetId(dto.getPetId());
        hs.setMentalState(dto.getMentalState());
        hs.setSkinWound(dto.getSkinWound());
        hs.setVomitDiarrhea(dto.getVomitDiarrhea());
        hs.setMedicationRecord(dto.getMedicationRecord());
        healthMapper.insert(hs);

        if ("PASSWORD".equals(dto.getAccessMethod())) {
            AccessCredential ac = new AccessCredential();
            ac.setOrderId(o.getId());
            ac.setCredentialStr(UUID.randomUUID().toString().substring(0, 8));
            ac.setStatus(CredentialStatus.PENDING.name());
            credentialMapper.insert(ac);
        }
        return o;
    }

    @Override
    public ServiceOrder getById(Long id) {
        ServiceOrder o = orderMapper.selectById(id);
        if (o == null) throw new BizException("订单不存在");
        return o;
    }

    @Override
    public List<ServiceOrder> listAll() {
        return orderMapper.selectList(null);
    }

    @Override
    public List<ServiceOrder> listByOwner(Long ownerId) {
        return orderMapper.selectList(new LambdaQueryWrapper<ServiceOrder>()
                .eq(ServiceOrder::getOwnerId, ownerId));
    }

    @Override
    @Transactional
    public void accept(Long orderId, Long sitterId) {
        ServiceOrder o = getById(orderId);
        OrderStateMachine.transition(o, OrderStatus.ACCEPTED);
        o.setSitterId(sitterId);
        orderMapper.updateById(o);
    }

    @Override
    @Transactional
    public void cancelFree(Long orderId) {
        ServiceOrder o = getById(orderId);
        if (!OrderStatus.PENDING_ACCEPT.name().equals(o.getStatus())) {
            throw new BizException("只有待接单可自由取消");
        }
        OrderStateMachine.transition(o, OrderStatus.CANCELLED);
        orderMapper.updateById(o);
    }
}