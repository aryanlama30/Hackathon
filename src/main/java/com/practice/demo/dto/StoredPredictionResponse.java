package com.practice.demo.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class StoredPredictionResponse {

    private Long id;
    private LocalDate predictionDate;
    private Long bentoId;
    private String bentoName;
    private int predictedDemand;
    private int predictedDemandMin;
    private int predictedDemandMax;
    private String confidence;
    private String explanation;
    private int recommendedProduction;
    private int estimatedWaste;
    private LocalDateTime generatedAt;

    public StoredPredictionResponse() {
    }

    public StoredPredictionResponse(Long id, LocalDate predictionDate, Long bentoId, String bentoName,
                                    int predictedDemand, int predictedDemandMin, int predictedDemandMax,
                                    String confidence, String explanation,
                                    int recommendedProduction, int estimatedWaste,
                                    LocalDateTime generatedAt) {
        this.id = id;
        this.predictionDate = predictionDate;
        this.bentoId = bentoId;
        this.bentoName = bentoName;
        this.predictedDemand = predictedDemand;
        this.predictedDemandMin = predictedDemandMin;
        this.predictedDemandMax = predictedDemandMax;
        this.confidence = confidence;
        this.explanation = explanation;
        this.recommendedProduction = recommendedProduction;
        this.estimatedWaste = estimatedWaste;
        this.generatedAt = generatedAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDate getPredictionDate() {
        return predictionDate;
    }

    public void setPredictionDate(LocalDate predictionDate) {
        this.predictionDate = predictionDate;
    }

    public Long getBentoId() {
        return bentoId;
    }

    public void setBentoId(Long bentoId) {
        this.bentoId = bentoId;
    }

    public String getBentoName() {
        return bentoName;
    }

    public void setBentoName(String bentoName) {
        this.bentoName = bentoName;
    }

    public int getPredictedDemand() {
        return predictedDemand;
    }

    public void setPredictedDemand(int predictedDemand) {
        this.predictedDemand = predictedDemand;
    }

    public int getPredictedDemandMin() {
        return predictedDemandMin;
    }

    public void setPredictedDemandMin(int predictedDemandMin) {
        this.predictedDemandMin = predictedDemandMin;
    }

    public int getPredictedDemandMax() {
        return predictedDemandMax;
    }

    public void setPredictedDemandMax(int predictedDemandMax) {
        this.predictedDemandMax = predictedDemandMax;
    }

    public String getConfidence() {
        return confidence;
    }

    public void setConfidence(String confidence) {
        this.confidence = confidence;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public int getRecommendedProduction() {
        return recommendedProduction;
    }

    public void setRecommendedProduction(int recommendedProduction) {
        this.recommendedProduction = recommendedProduction;
    }

    public int getEstimatedWaste() {
        return estimatedWaste;
    }

    public void setEstimatedWaste(int estimatedWaste) {
        this.estimatedWaste = estimatedWaste;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(LocalDateTime generatedAt) {
        this.generatedAt = generatedAt;
    }
}
