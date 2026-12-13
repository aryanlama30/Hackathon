package com.practice.demo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "bento.prediction")
public class PredictionProperties {

    private double safetyBufferPercent = 10.0;
    private int historyWindowDays = 28;
    private int recentWindowDays = 7;
    private int trendWindowDays = 7;
    private int dayOfWeekMinSamples = 2;
    private int interactionLookbackDays = 7;
    private double interactionWeight = 0.2;

    public double getSafetyBufferPercent() {
        return safetyBufferPercent;
    }

    public void setSafetyBufferPercent(double safetyBufferPercent) {
        this.safetyBufferPercent = safetyBufferPercent;
    }

    public int getHistoryWindowDays() {
        return historyWindowDays;
    }

    public void setHistoryWindowDays(int historyWindowDays) {
        this.historyWindowDays = historyWindowDays;
    }

    public int getRecentWindowDays() {
        return recentWindowDays;
    }

    public void setRecentWindowDays(int recentWindowDays) {
        this.recentWindowDays = recentWindowDays;
    }

    public int getTrendWindowDays() {
        return trendWindowDays;
    }

    public void setTrendWindowDays(int trendWindowDays) {
        this.trendWindowDays = trendWindowDays;
    }

    public int getDayOfWeekMinSamples() {
        return dayOfWeekMinSamples;
    }

    public void setDayOfWeekMinSamples(int dayOfWeekMinSamples) {
        this.dayOfWeekMinSamples = dayOfWeekMinSamples;
    }

    public int getInteractionLookbackDays() {
        return interactionLookbackDays;
    }

    public void setInteractionLookbackDays(int interactionLookbackDays) {
        this.interactionLookbackDays = interactionLookbackDays;
    }

    public double getInteractionWeight() {
        return interactionWeight;
    }

    public void setInteractionWeight(double interactionWeight) {
        this.interactionWeight = interactionWeight;
    }
}