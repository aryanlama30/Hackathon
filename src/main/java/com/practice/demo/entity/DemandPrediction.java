package com.practice.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "demand_predictions")
public class DemandPrediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "prediction_date", nullable = false)
    private LocalDate predictionDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bento_id", nullable = false)
    private Bento bento;

    @Column(nullable = false)
    private int predictedDemand;

    @Column(nullable = false)
    private int recommendedProduction;

    @Column(nullable = false)
    private int estimatedWaste;

    @Column(nullable = false)
    private LocalDateTime generatedAt;

    public DemandPrediction() {
    }

    public DemandPrediction(LocalDate predictionDate, Bento bento, int predictedDemand,
                            int recommendedProduction, int estimatedWaste, LocalDateTime generatedAt) {
        this.predictionDate = predictionDate;
        this.bento = bento;
        this.predictedDemand = predictedDemand;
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

    public Bento getBento() {
        return bento;
    }

    public void setBento(Bento bento) {
        this.bento = bento;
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

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(LocalDateTime generatedAt) {
        this.generatedAt = generatedAt;
    }
}