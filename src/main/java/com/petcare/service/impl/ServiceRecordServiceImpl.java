package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.petcare.common.BizException;
import com.petcare.common.OrderStateMachine;
import com.petcare.dto.ServiceRecordDTO;
import com.petcare.entity.ServiceOrder;
import com.petcare.entity.ServiceRecord;
import com.petcare.enums.OrderStatus;
import com.petcare.mapper.ServiceOrderMapper;
import com.petcare.mapper.ServiceRecordMapper;
import com.petcare.service.ServiceRecordService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class ServiceRecordServiceImpl implements ServiceRecordService {

    private final ServiceOrderMapper orderMapper;
    private final ServiceRecordMapper recordMapper;

    public ServiceRecordServiceImpl(ServiceOrderMapper orderMapper,
                                    ServiceRecordMapper recordMapper) {
        this.orderMapper = orderMapper;
        this.recordMapper = recordMapper;
    }

    @Override
    @Transactional
    public ServiceRecord start(Long orderId, Long sitterId) {
        ServiceOrder o = orderMapper.selectById(orderId);
        if (o == null) throw new BizException("订单不存在");
        OrderStateMachine.transition(o, OrderStatus.IN_SERVICE);
        orderMapper.updateById(o);

        ServiceRecord r = new ServiceRecord();
        r.setOrderId(orderId);
        r.setSitterId(sitterId);
        r.setCheckinTime(LocalDateTime.now());
        r.setStatus("ONGOING");
        recordMapper.insert(r);
        return r;
    }

    @Override
    @Transactional
    public ServiceRecord finish(ServiceRecordDTO dto) {
        ServiceRecord r = recordMapper.selectOne(new LambdaQueryWrapper<ServiceRecord>()
                .eq(ServiceRecord::getOrderId, dto.getOrderId()));
        if (r == null) throw new BizException("服务记录不存在");

        r.setCheckoutTime(LocalDateTime.now());
        r.setDuration(dto.getDuration());
        r.setStatus("FINISHED");
        recordMapper.updateById(r);

        ServiceOrder o = orderMapper.selectById(dto.getOrderId());
        OrderStateMachine.transition(o, OrderStatus.REPORT_PENDING);
        orderMapper.updateById(o);
        return r;
    }
}