package com.practice.demo.dto;

import java.time.LocalDate;
import java.util.List;

public class PredictionResponse {

    private LocalDate predictionDate;
    private List<PredictionItemResponse> predictions;

    public PredictionResponse() {
    }

    public PredictionResponse(LocalDate predictionDate, List<PredictionItemResponse> predictions) {
        this.predictionDate = predictionDate;
        this.predictions = predictions;
    }

    public LocalDate getPredictionDate() {
        return predictionDate;
    }

    public void setPredictionDate(LocalDate predictionDate) {
        this.predictionDate = predictionDate;
    }

    public List<PredictionItemResponse> getPredictions() {
        return predictions;
    }

    public void setPredictions(List<PredictionItemResponse> predictions) {
        this.predictions = predictions;
    }
}