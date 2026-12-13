package com.practice.demo.controller;

import com.practice.demo.dto.DailySalesRequest;
import com.practice.demo.dto.DailySalesResponse;
import com.practice.demo.dto.SalesSummaryResponse;
import com.practice.demo.service.DailySalesService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/sales")
public class DailySalesController {

    private final DailySalesService dailySalesService;

    public DailySalesController(DailySalesService dailySalesService) {
        this.dailySalesService = dailySalesService;
    }

    @GetMapping
    public List<DailySalesResponse> getSales(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return dailySalesService.findAll(date);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DailySalesResponse createSales(@Valid @RequestBody DailySalesRequest request) {
        return dailySalesService.create(request);
    }

    @GetMapping("/summary")
    public SalesSummaryResponse getSummary() {
        return dailySalesService.summary();
    }
}