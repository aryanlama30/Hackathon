package com.practice.demo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Tuning parameters for the rule-based demand forecasting algorithm.
 */
@Component
@ConfigurationProperties(prefix = "bento.prediction")
public class PredictionProperties {

    /** How many days of history, counting back from the prediction date, are considered. */
    private int historyWindowDays = 28;

    /** Size of the short-term window (most recent available days). */
    private int recentWindowDays = 7;

    /** Size of the medium-term window (most recent available days). */
    private int mediumWindowDays = 14;

    /** Minimum number of same-weekday samples required to use the weekday component. */
    private int dayOfWeekMinSamples = 2;

    /** Lookback window for customer interaction signals (pickups/returns/relocations). */
    private int interactionLookbackDays = 7;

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

    public int getMediumWindowDays() {
        return mediumWindowDays;
    }

    public void setMediumWindowDays(int mediumWindowDays) {
        this.mediumWindowDays = mediumWindowDays;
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
}
