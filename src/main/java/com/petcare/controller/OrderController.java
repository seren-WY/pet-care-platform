package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.dto.OrderCreateDTO;
import com.petcare.entity.ServiceOrder;
import com.petcare.service.OrderService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/order")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public Result<ServiceOrder> create(@RequestBody OrderCreateDTO dto) {
        return Result.success(orderService.create(dto));
    }

    @GetMapping("/{id}")
    public Result<ServiceOrder> get(@PathVariable Long id) {
        return Result.success(orderService.getById(id));
    }

    @GetMapping("/list")
    public Result<List<ServiceOrder>> list() {
        return Result.success(orderService.listAll());
    }

    @GetMapping("/owner/{ownerId}")
    public Result<List<ServiceOrder>> listByOwner(@PathVariable Long ownerId) {
        return Result.success(orderService.listByOwner(ownerId));
    }

    @PostMapping("/{id}/accept")
    public Result<Void> accept(@PathVariable Long id, @RequestParam Long sitterId) {
        orderService.accept(id, sitterId);
        return Result.success();
    }

    @PostMapping("/{id}/cancel-free")
    public Result<Void> cancelFree(@PathVariable Long id) {
        orderService.cancelFree(id);
        return Result.success();
    }
}