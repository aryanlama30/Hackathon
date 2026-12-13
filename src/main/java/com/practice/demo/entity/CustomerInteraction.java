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

@Entity
@Table(name = "customer_interactions")
public class CustomerInteraction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bento_id", nullable = false)
    private Bento bento;

    @Column(name = "interaction_date", nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private int pickups;

    @Column(nullable = false)
    private int returns;

    @Column(nullable = false)
    private int relocations;

    public CustomerInteraction() {
    }

    public CustomerInteraction(Bento bento, LocalDate date, int pickups, int returns, int relocations) {
        this.bento = bento;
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

    public Bento getBento() {
        return bento;
    }

    public void setBento(Bento bento) {
        this.bento = bento;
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