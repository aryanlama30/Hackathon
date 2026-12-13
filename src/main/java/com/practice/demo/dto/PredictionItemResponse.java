package com.practice.demo.dto;

public class PredictionItemResponse {

    private Long bentoId;
    private String bentoName;
    private int predictedDemand;
    private int predictedDemandMin;
    private int predictedDemandMax;
    private String confidence;
    private String explanation;
    private int recommendedProduction;
    private int estimatedWaste;

    public PredictionItemResponse() {
    }

    public PredictionItemResponse(Long bentoId, String bentoName, int predictedDemand,
                                  int predictedDemandMin, int predictedDemandMax,
                                  String confidence, String explanation,
                                  int recommendedProduction, int estimatedWaste) {
        this.bentoId = bentoId;
        this.bentoName = bentoName;
        this.predictedDemand = predictedDemand;
        this.predictedDemandMin = predictedDemandMin;
        this.predictedDemandMax = predictedDemandMax;
        this.confidence = confidence;
        this.explanation = explanation;
        this.recommendedProduction = recommendedProduction;
        this.estimatedWaste = estimatedWaste;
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
}
