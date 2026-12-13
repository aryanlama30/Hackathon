package com.practice.demo.controller;

import com.practice.demo.dto.BentoRequest;
import com.practice.demo.dto.BentoResponse;
import com.practice.demo.service.BentoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/bentos")
public class BentoController {

    private final BentoService bentoService;

    public BentoController(BentoService bentoService) {
        this.bentoService = bentoService;
    }

    @GetMapping
    public List<BentoResponse> getAllBentos() {
        return bentoService.findAll();
    }

    @GetMapping("/{id}")
    public BentoResponse getBentoById(@PathVariable Long id) {
        return bentoService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BentoResponse createBento(@Valid @RequestBody BentoRequest request) {
        return bentoService.create(request);
    }

    @PutMapping("/{id}")
    public BentoResponse updateBento(@PathVariable Long id, @Valid @RequestBody BentoRequest request) {
        return bentoService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBento(@PathVariable Long id) {
        bentoService.delete(id);
        return ResponseEntity.noContent().build();
    }
}