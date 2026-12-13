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

    /**
     * Actual customer demand for the day, including unmet demand caused by
     * stockouts. Null means the demand was not measured, so quantity sold is
     * used as the best available estimate (which underestimates demand on
     * sold-out days).
     */
    @Column(name = "actual_demand")
    private Integer actualDemand;

    @Column(length = 20)
    private String weather;

    @Column
    private Integer temperature;

    @Column(nullable = false, columnDefinition = "boolean default false not null")
    private boolean holiday;

    public DailySales() {
    }

    public DailySales(Bento bento, LocalDate date, int quantityProduced, int quantitySold,
                      int quantityWasted, double discountApplied) {
        this(bento, date, quantityProduced, quantitySold, quantityWasted, discountApplied,
                null, null, null, false);
    }

    public DailySales(Bento bento, LocalDate date, int quantityProduced, int quantitySold,
                      int quantityWasted, double discountApplied, Integer actualDemand,
                      String weather, Integer temperature, boolean holiday) {
        this.bento = bento;
        this.date = date;
        this.quantityProduced = quantityProduced;
        this.quantitySold = quantitySold;
        this.quantityWasted = quantityWasted;
        this.discountApplied = discountApplied;
        this.actualDemand = actualDemand;
        this.weather = weather;
        this.temperature = temperature;
        this.holiday = holiday;
    }

    /**
     * Demand observed on this day. Uses actual demand when recorded so that
     * unmet demand from stockouts is not mistaken for low demand.
     */
    public int getEffectiveDemand() {
        return actualDemand != null ? actualDemand : quantitySold;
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

    public Integer getActualDemand() {
        return actualDemand;
    }

    public void setActualDemand(Integer actualDemand) {
        this.actualDemand = actualDemand;
    }

    public String getWeather() {
        return weather;
    }

    public void setWeather(String weather) {
        this.weather = weather;
    }

    public Integer getTemperature() {
        return temperature;
    }

    public void setTemperature(Integer temperature) {
        this.temperature = temperature;
    }

    public boolean isHoliday() {
        return holiday;
    }

    public void setHoliday(boolean holiday) {
        this.holiday = holiday;
    }
}