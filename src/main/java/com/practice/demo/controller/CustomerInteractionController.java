package com.practice.demo.controller;

import com.practice.demo.dto.CustomerInteractionRequest;
import com.practice.demo.dto.CustomerInteractionResponse;
import com.practice.demo.service.CustomerInteractionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/interactions")
public class CustomerInteractionController {

    private final CustomerInteractionService customerInteractionService;

    public CustomerInteractionController(CustomerInteractionService customerInteractionService) {
        this.customerInteractionService = customerInteractionService;
    }

    @GetMapping
    public List<CustomerInteractionResponse> getInteractions() {
        return customerInteractionService.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerInteractionResponse createInteraction(
            @Valid @RequestBody CustomerInteractionRequest request) {
        return customerInteractionService.create(request);
    }
}