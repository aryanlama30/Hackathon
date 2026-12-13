package com.practice.demo.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public class DailySalesRequest {

    @NotNull(message = "bentoId is required")
    private Long bentoId;

    @NotNull(message = "date is required")
    private LocalDate date;

    @NotNull(message = "quantityProduced is required")
    @Min(value = 0, message = "quantityProduced cannot be negative")
    private Integer quantityProduced;

    @NotNull(message = "quantitySold is required")
    @Min(value = 0, message = "quantitySold cannot be negative")
    private Integer quantitySold;

    @NotNull(message = "quantityWasted is required")
    @Min(value = 0, message = "quantityWasted cannot be negative")
    private Integer quantityWasted;

    @DecimalMin(value = "0.0", message = "discountApplied cannot be negative")
    @DecimalMax(value = "100.0", message = "discountApplied cannot exceed 100")
    private Double discountApplied;

    public DailySalesRequest() {
    }

    public Long getBentoId() {
        return bentoId;
    }

    public void setBentoId(Long bentoId) {
        this.bentoId = bentoId;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public Integer getQuantityProduced() {
        return quantityProduced;
    }

    public void setQuantityProduced(Integer quantityProduced) {
        this.quantityProduced = quantityProduced;
    }

    public Integer getQuantitySold() {
        return quantitySold;
    }

    public void setQuantitySold(Integer quantitySold) {
        this.quantitySold = quantitySold;
    }

    public Integer getQuantityWasted() {
        return quantityWasted;
    }

    public void setQuantityWasted(Integer quantityWasted) {
        this.quantityWasted = quantityWasted;
    }

    public Double getDiscountApplied() {
        return discountApplied;
    }

    public void setDiscountApplied(Double discountApplied) {
        this.discountApplied = discountApplied;
    }
}