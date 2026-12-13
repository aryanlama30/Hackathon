package com.practice.demo.dto;

public class PredictionItemResponse {

    private Long bentoId;
    private String bentoName;
    private int predictedDemand;
    private int recommendedProduction;
    private int estimatedWaste;

    public PredictionItemResponse() {
    }

    public PredictionItemResponse(Long bentoId, String bentoName, int predictedDemand,
                                  int recommendedProduction, int estimatedWaste) {
        this.bentoId = bentoId;
        this.bentoName = bentoName;
        this.predictedDemand = predictedDemand;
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