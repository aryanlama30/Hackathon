package com.practice.demo.service;

import com.practice.demo.dto.CustomerInteractionRequest;
import com.practice.demo.dto.CustomerInteractionResponse;
import com.practice.demo.entity.Bento;
import com.practice.demo.entity.CustomerInteraction;
import com.practice.demo.exception.ResourceNotFoundException;
import com.practice.demo.repository.BentoRepository;
import com.practice.demo.repository.CustomerInteractionRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CustomerInteractionService {

    private final CustomerInteractionRepository customerInteractionRepository;
    private final BentoRepository bentoRepository;

    public CustomerInteractionService(CustomerInteractionRepository customerInteractionRepository,
                                      BentoRepository bentoRepository) {
        this.customerInteractionRepository = customerInteractionRepository;
        this.bentoRepository = bentoRepository;
    }

    @Transactional(readOnly = true)
    public List<CustomerInteractionResponse> findAll() {
        return customerInteractionRepository
                .findAll(Sort.by(Sort.Direction.ASC, "date").and(Sort.by(Sort.Direction.ASC, "id")))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public CustomerInteractionResponse create(CustomerInteractionRequest request) {
        Bento bento = bentoRepository.findById(request.getBentoId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Bento not found with id " + request.getBentoId()));

        int pickups = request.getPickups();
        int returns = request.getReturns();
        int relocations = request.getRelocations();

        if (pickups < 0 || returns < 0 || relocations < 0) {
            throw new IllegalArgumentException("Interaction quantities cannot be negative");
        }

        CustomerInteraction interaction =
                new CustomerInteraction(bento, request.getDate(), pickups, returns, relocations);
        return toResponse(customerInteractionRepository.save(interaction));
    }

    private CustomerInteractionResponse toResponse(CustomerInteraction interaction) {
        return new CustomerInteractionResponse(
                interaction.getId(),
                interaction.getBento().getId(),
                interaction.getBento().getName(),
                interaction.getDate(),
                interaction.getPickups(),
                interaction.getReturns(),
                interaction.getRelocations());
    }
}