package com.gametime.checkout.controller;

import com.gametime.checkout.controller.dto.NeedsAttentionOrderResponse;
import com.gametime.checkout.service.CustomerService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/customer-service")
public class CustomerServiceController {

    private final CustomerService customerService;

    public CustomerServiceController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping("/orders/needs-attention")
    public NeedsAttentionOrderResponse getNeedsAttentionOrders(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String paginationCursor,
            @RequestParam(defaultValue = "50") int limit) {
        return customerService.getNeedsAttentionOrders(startDate, endDate, paginationCursor, limit);
    }
}
