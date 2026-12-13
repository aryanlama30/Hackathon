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
@Table(name = "daily_sales")
public class DailySales {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bento_id", nullable = false)
    private Bento bento;

    @Column(name = "sales_date", nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private int quantityProduced;

    @Column(nullable = false)
    private int quantitySold;

    @Column(nullable = false)
    private int quantityWasted;

    @Column(nullable = false)
    private double discountApplied;

    public DailySales() {
    }

    public DailySales(Bento bento, LocalDate date, int quantityProduced, int quantitySold,
                      int quantityWasted, double discountApplied) {
        this.bento = bento;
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