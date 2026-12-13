package com.practice.demo.service;

import com.practice.demo.config.PredictionProperties;
import com.practice.demo.dto.PredictionItemResponse;
import com.practice.demo.dto.PredictionResponse;
import com.practice.demo.dto.StoredPredictionResponse;
import com.practice.demo.entity.Bento;
import com.practice.demo.entity.CustomerInteraction;
import com.practice.demo.entity.DailySales;
import com.practice.demo.entity.DemandPrediction;
import com.practice.demo.exception.ResourceNotFoundException;
import com.practice.demo.repository.BentoRepository;
import com.practice.demo.repository.CustomerInteractionRepository;
import com.practice.demo.repository.DailySalesRepository;
import com.practice.demo.repository.DemandPredictionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class PredictionService {

    private final BentoRepository bentoRepository;
    private final DailySalesRepository dailySalesRepository;
    private final CustomerInteractionRepository customerInteractionRepository;
    private final DemandPredictionRepository demandPredictionRepository;
    private final PredictionProperties properties;

    public PredictionService(BentoRepository bentoRepository,
                             DailySalesRepository dailySalesRepository,
                             CustomerInteractionRepository customerInteractionRepository,
                             DemandPredictionRepository demandPredictionRepository,
                             PredictionProperties properties) {
        this.bentoRepository = bentoRepository;
        this.dailySalesRepository = dailySalesRepository;
        this.customerInteractionRepository = customerInteractionRepository;
        this.demandPredictionRepository = demandPredictionRepository;
        this.properties = properties;
    }

    @Transactional
    public PredictionResponse generate(LocalDate predictionDate) {
        List<Bento> activeBentos = bentoRepository.findByActiveTrue();
        LocalDateTime generatedAt = LocalDateTime.now();

        demandPredictionRepository.deleteByPredictionDate(predictionDate);

        List<DemandPrediction> saved = new ArrayList<>();
        for (Bento bento : activeBentos) {
            DemandPrediction prediction = calculate(bento, predictionDate, generatedAt);
            saved.add(demandPredictionRepository.save(prediction));
        }

        saved.sort((a, b) -> Long.compare(a.getBento().getId(), b.getBento().getId()));
        List<PredictionItemResponse> items = saved.stream().map(this::toItem).toList();
        return new PredictionResponse(predictionDate, items);
    }

    @Transactional(readOnly = true)
    public List<StoredPredictionResponse> findAll() {
        return demandPredictionRepository.findAllByOrderByPredictionDateDescIdAsc()
                .stream()
                .map(this::toStored)
                .toList();
    }

    @Transactional(readOnly = true)
    public PredictionResponse findLatest() {
        DemandPrediction latest = demandPredictionRepository
                .findFirstByOrderByPredictionDateDescIdDesc()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No predictions have been generated yet. Call POST /api/predictions/generate first."));

        List<DemandPrediction> batch =
                demandPredictionRepository.findByPredictionDate(latest.getPredictionDate());
        batch.sort((a, b) -> Long.compare(a.getBento().getId(), b.getBento().getId()));

        List<PredictionItemResponse> items = batch.stream().map(this::toItem).toList();
        return new PredictionResponse(latest.getPredictionDate(), items);
    }

    private DemandPrediction calculate(Bento bento, LocalDate predictionDate, LocalDateTime generatedAt) {
        LocalDate historyStart = predictionDate.minusDays(properties.getHistoryWindowDays());
        LocalDate historyEnd = predictionDate.minusDays(1);

        List<DailySales> sales = dailySalesRepository
                .findByBentoIdAndDateBetweenOrderByDateAsc(bento.getId(), historyStart, historyEnd);

        if (sales.isEmpty()) {
            return new DemandPrediction(predictionDate, bento, 0, 0, 0, generatedAt);
        }

        double recentAverage = averageSold(
                sales, predictionDate.minusDays(properties.getRecentWindowDays()), historyEnd);
        if (Double.isNaN(recentAverage)) {
            recentAverage = averageSold(sales, historyStart, historyEnd);
        }

        double baseDemand = recentAverage;
        long dayOfWeekSamples = countForDayOfWeek(sales, predictionDate.getDayOfWeek());
        if (dayOfWeekSamples >= properties.getDayOfWeekMinSamples()) {
            double dayOfWeekAverage = averageSoldForDayOfWeek(sales, predictionDate.getDayOfWeek());
            if (!Double.isNaN(dayOfWeekAverage)) {
                baseDemand = (dayOfWeekAverage * 0.6) + (recentAverage * 0.4);
            }
        }

        baseDemand *= trendFactor(sales, historyEnd);

        double interactionSignal = interactionSignal(bento.getId(), predictionDate);
        double adjustedDemand = Math.max(0.0, baseDemand + (properties.getInteractionWeight() * interactionSignal));

        int predictedDemand = (int) Math.round(adjustedDemand);
        int recommendedProduction = (int) Math.ceil(
                adjustedDemand * (1.0 + (properties.getSafetyBufferPercent() / 100.0)));
        recommendedProduction = Math.max(recommendedProduction, predictedDemand);
        int estimatedWaste = Math.max(0, recommendedProduction - predictedDemand);

        return new DemandPrediction(predictionDate, bento, predictedDemand, recommendedProduction,
                estimatedWaste, generatedAt);
    }

    private double averageSold(List<DailySales> sales, LocalDate from, LocalDate to) {
        long total = 0;
        int count = 0;
        for (DailySales record : sales) {
            LocalDate date = record.getDate();
            if (!date.isBefore(from) && !date.isAfter(to)) {
                total += record.getQuantitySold();
                count++;
            }
        }
        return count == 0 ? Double.NaN : (double) total / count;
    }

    private long countForDayOfWeek(List<DailySales> sales, DayOfWeek dayOfWeek) {
        return sales.stream().filter(record -> record.getDate().getDayOfWeek() == dayOfWeek).count();
    }

    private double averageSoldForDayOfWeek(List<DailySales> sales, DayOfWeek dayOfWeek) {
        long total = 0;
        int count = 0;
        for (DailySales record : sales) {
            if (record.getDate().getDayOfWeek() == dayOfWeek) {
                total += record.getQuantitySold();
                count++;
            }
        }
        return count == 0 ? Double.NaN : (double) total / count;
    }

    private double trendFactor(List<DailySales> sales, LocalDate historyEnd) {
        int trendDays = properties.getTrendWindowDays();
        LocalDate recentStart = historyEnd.minusDays(trendDays - 1L);
        LocalDate previousEnd = recentStart.minusDays(1);
        LocalDate previousStart = previousEnd.minusDays(trendDays - 1L);

        double recentAverage = averageSold(sales, recentStart, historyEnd);
        double previousAverage = averageSold(sales, previousStart, previousEnd);

        if (Double.isNaN(recentAverage) || Double.isNaN(previousAverage) || previousAverage <= 0) {
            return 1.0;
        }

        double change = (recentAverage - previousAverage) / previousAverage;
        change = Math.max(-0.25, Math.min(0.25, change));
        return 1.0 + change;
    }

    private double interactionSignal(Long bentoId, LocalDate predictionDate) {
        LocalDate from = predictionDate.minusDays(properties.getInteractionLookbackDays());
        LocalDate to = predictionDate.minusDays(1);

        List<CustomerInteraction> interactions = customerInteractionRepository
                .findByBentoIdAndDateBetweenOrderByDateAsc(bentoId, from, to);

        if (interactions.isEmpty()) {
            return 0.0;
        }

        double pickups = 0;
        double returns = 0;
        double relocations = 0;
        for (CustomerInteraction interaction : interactions) {
            pickups += interaction.getPickups();
            returns += interaction.getReturns();
            relocations += interaction.getRelocations();
        }

        double netSignal = pickups - returns - (0.5 * relocations);
        return netSignal / interactions.size();
    }

    private PredictionItemResponse toItem(DemandPrediction prediction) {
        return new PredictionItemResponse(
                prediction.getBento().getId(),
                prediction.getBento().getName(),
                prediction.getPredictedDemand(),
                prediction.getRecommendedProduction(),
                prediction.getEstimatedWaste());
    }

    private StoredPredictionResponse toStored(DemandPrediction prediction) {
        return new StoredPredictionResponse(
                prediction.getId(),
                prediction.getPredictionDate(),
                prediction.getBento().getId(),
                prediction.getBento().getName(),
                prediction.getPredictedDemand(),
                prediction.getRecommendedProduction(),
                prediction.getEstimatedWaste(),
                prediction.getGeneratedAt());
    }
}