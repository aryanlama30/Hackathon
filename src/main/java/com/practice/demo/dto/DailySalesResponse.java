package com.practice.demo.dto;

import java.time.LocalDate;

public class DailySalesResponse {

    private Long id;
    private Long bentoId;
    private String bentoName;
    private LocalDate date;
    private int quantityProduced;
    private int quantitySold;
    private int quantityWasted;
    private double discountApplied;

    public DailySalesResponse() {
    }

    public DailySalesResponse(Long id, Long bentoId, String bentoName, LocalDate date, int quantityProduced,
                              int quantitySold, int quantityWasted, double discountApplied) {
        this.id = id;
        this.bentoId = bentoId;
        this.bentoName = bentoName;
        this.date = date;
        this.quantityProduced = quantityProduced;
        this.quantitySold = quantitySold;
        this.quantityWasted = quantityWasted;
        this.discountApplied = discountApplied;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public int getQuantityProduced() {
        return quantityProduced;
    }

    public void setQuantityProduced(int quantityProduced) {
        this.quantityProduced = quantityProduced;
    }

    public int getQuantitySold() {
        return quantitySold;
    }

    public void setQuantitySold(int quantitySold) {
        this.quantitySold = quantitySold;
    }

    public int getQuantityWasted() {
        return quantityWasted;
    }

    public void setQuantityWasted(int quantityWasted) {
        this.quantityWasted = quantityWasted;
    }

    public double getDiscountApplied() {
        return discountApplied;
    }

    public void setDiscountApplied(double discountApplied) {
        this.discountApplied = discountApplied;
    }
}