package com.practice.demo.dto;

import java.time.LocalDate;

public class CustomerInteractionResponse {

    private Long id;
    private Long bentoId;
    private String bentoName;
    private LocalDate date;
    private int pickups;
    private int returns;
    private int relocations;

    public CustomerInteractionResponse() {
    }

    public CustomerInteractionResponse(Long id, Long bentoId, String bentoName, LocalDate date,
                                       int pickups, int returns, int relocations) {
        this.id = id;
        this.bentoId = bentoId;
        this.bentoName = bentoName;
        this.date = date;
        this.pickups = pickups;
        this.returns = returns;
        this.relocations = relocations;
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

    public int getPickups() {
        return pickups;
    }

    public void setPickups(int pickups) {
        this.pickups = pickups;
    }

    public int getReturns() {
        return returns;
    }

    public void setReturns(int returns) {
        this.returns = returns;
    }

    public int getRelocations() {
        return relocations;
    }

    public void setRelocations(int relocations) {
        this.relocations = relocations;
    }
}