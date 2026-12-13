package com.practice.demo.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public class PredictionRequest {

    @NotNull(message = "predictionDate is required")
    private LocalDate predictionDate;

    public PredictionRequest() {
    }

    public LocalDate getPredictionDate() {
        return predictionDate;
    }

    public void setPredictionDate(LocalDate predictionDate) {
        this.predictionDate = predictionDate;
    }
}