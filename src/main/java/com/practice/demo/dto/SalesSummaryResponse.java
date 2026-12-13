package com.practice.demo.dto;

public class SalesSummaryResponse {

    private long totalProduced;
    private long totalSold;
    private long totalWasted;
    private double wastePercentage;
    private long totalRecords;
    private double totalRevenue;

    public SalesSummaryResponse() {
    }

    public SalesSummaryResponse(long totalProduced, long totalSold, long totalWasted, double wastePercentage,
                                long totalRecords, double totalRevenue) {
        this.totalProduced = totalProduced;
        this.totalSold = totalSold;
        this.totalWasted = totalWasted;
        this.wastePercentage = wastePercentage;
        this.totalRecords = totalRecords;
        this.totalRevenue = totalRevenue;
    }

    public long getTotalProduced() {
        return totalProduced;
    }

    public void setTotalProduced(long totalProduced) {
        this.totalProduced = totalProduced;
    }

    public long getTotalSold() {
        return totalSold;
    }

    public void setTotalSold(long totalSold) {
        this.totalSold = totalSold;
    }

    public long getTotalWasted() {
        return totalWasted;
    }

    public void setTotalWasted(long totalWasted) {
        this.totalWasted = totalWasted;
    }

    public double getWastePercentage() {
        return wastePercentage;
    }

    public void setWastePercentage(double wastePercentage) {
        this.wastePercentage = wastePercentage;
    }

    public long getTotalRecords() {
        return totalRecords;
    }

    public void setTotalRecords(long totalRecords) {
        this.totalRecords = totalRecords;
    }

    public double getTotalRevenue() {
        return totalRevenue;
    }

    public void setTotalRevenue(double totalRevenue) {
        this.totalRevenue = totalRevenue;
    }
}