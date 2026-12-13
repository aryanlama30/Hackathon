package com.practice.demo.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public class CustomerInteractionRequest {

    @NotNull(message = "bentoId is required")
    private Long bentoId;

    @NotNull(message = "date is required")
    private LocalDate date;

    @NotNull(message = "pickups is required")
    @Min(value = 0, message = "pickups cannot be negative")
    private Integer pickups;

    @NotNull(message = "returns is required")
    @Min(value = 0, message = "returns cannot be negative")
    private Integer returns;

    @NotNull(message = "relocations is required")
    @Min(value = 0, message = "relocations cannot be negative")
    private Integer relocations;

    public CustomerInteractionRequest() {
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

    public Integer getPickups() {
        return pickups;
    }

    public void setPickups(Integer pickups) {
        this.pickups = pickups;
    }

    public Integer getReturns() {
        return returns;
    }

    public void setReturns(Integer returns) {
        this.returns = returns;
    }

    public Integer getRelocations() {
        return relocations;
    }

    public void setRelocations(Integer relocations) {
        this.relocations = relocations;
    }
}