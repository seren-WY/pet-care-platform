package com.petcare.service;

import com.petcare.dto.OrderCreateDTO;
import com.petcare.entity.ServiceOrder;
import java.util.List;

public interface OrderService {
    ServiceOrder create(OrderCreateDTO dto);
    ServiceOrder getById(Long id);
    List<ServiceOrder> listAll();
    List<ServiceOrder> lowScore();
    List<ServiceOrder> listByOwner(Long ownerId);
    void accept(Long orderId, Long sitterId);
    void cancelFree(Long orderId);
}
