package com.practice.demo.controller;

import com.practice.demo.dto.PredictionRequest;
import com.practice.demo.dto.PredictionResponse;
import com.practice.demo.dto.StoredPredictionResponse;
import com.practice.demo.service.PredictionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/predictions")
public class PredictionController {

    private final PredictionService predictionService;

    public PredictionController(PredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @PostMapping("/generate")
    public PredictionResponse generatePredictions(@Valid @RequestBody PredictionRequest request) {
        return predictionService.generate(request.getPredictionDate());
    }

    @GetMapping
    public List<StoredPredictionResponse> getAllPredictions() {
        return predictionService.findAll();
    }

    @GetMapping("/latest")
    public PredictionResponse getLatestPredictions() {
        return predictionService.findLatest();
    }
}