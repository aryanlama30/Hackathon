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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Rule-based demand forecasting for supermarket bentos.
 * <p>
 * For each active bento the forecast combines three historical signals:<br>
 * 50% average demand over the most recent 7 available days,<br>
 * 30% average demand on the same weekday as the prediction date,<br>
 * 20% average demand over the most recent 14 available days.<br>
 * When a component has no data, its weight is redistributed proportionally
 * across the available components.
 * <p>
 * On top of the weighted base, small, bounded adjustments are applied only
 * when supported by the data: weekend balance, recurring weekday discounts
 * and customer interaction signals. The result is a demand RANGE whose width
 * comes from historical day-to-day demand variability, plus a LOW / MEDIUM /
 * HIGH confidence level and a human-readable explanation.
 * <p>
 * Demand is taken from {@code actualDemand} when recorded, so unmet demand
 * caused by stockouts is not misread as low demand; otherwise quantity sold
 * is used.
 */
@Service
public class PredictionService {

    private static final Logger log = LoggerFactory.getLogger(PredictionService.class);

    public static final String CONFIDENCE_LOW = "LOW";
    public static final String CONFIDENCE_MEDIUM = "MEDIUM";
    public static final String CONFIDENCE_HIGH = "HIGH";

    private static final double WEIGHT_RECENT = 0.50;
    private static final double WEIGHT_WEEKDAY = 0.30;
    private static final double WEIGHT_MEDIUM = 0.20;

    /** Hard bounds for the combined adjustment factor, keeping corrections conservative. */
    private static final double ADJUSTMENT_MIN = 0.85;
    private static final double ADJUSTMENT_MAX = 1.20;

    private static final double WEEKEND_RATIO_MIN = 0.85;
    private static final double WEEKEND_RATIO_MAX = 1.20;
    private static final double DISCOUNT_FACTOR_MAX = 1.15;
    private static final double INTERACTION_FACTOR_MIN = 0.90;
    private static final double INTERACTION_FACTOR_MAX = 1.10;

    private static final double RANGE_STD_MULTIPLIER = 1.15;
    private static final double RANGE_MIN_RELATIVE_HALF_WIDTH = 0.08;
    private static final double WEATHER_SPREAD_RANGE_SHARE = 0.25;
    private static final double HOLIDAY_UPLIFT_RANGE_SHARE = 0.50;

    private static final double HIGH_CONFIDENCE_MAX_CV = 0.20;
    private static final double MEDIUM_CONFIDENCE_MAX_CV = 0.35;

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
        log.info("Generating demand predictions for {} across {} active bento(s)",
                predictionDate, activeBentos.size());

        demandPredictionRepository.deleteByPredictionDate(predictionDate);

        List<DemandPrediction> saved = new ArrayList<>();
        for (Bento bento : activeBentos) {
            DemandPrediction prediction = calculate(bento, predictionDate, generatedAt);
            saved.add(demandPredictionRepository.save(prediction));
        }

        saved.sort((a, b) -> Long.compare(a.getBento().getId(), b.getBento().getId()));
        log.info("Generated {} prediction(s) for {}", saved.size(), predictionDate);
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
        boolean outOfWindowHistoryUsed = false;

        List<DailySales> sales = dailySalesRepository
                .findByBentoIdAndDateBetweenOrderByDateAsc(bento.getId(), historyStart, historyEnd);
        log.debug("Bento #{} '{}': {} sales record(s) in window {} -> {}",
                bento.getId(), bento.getName(), sales.size(), historyStart, historyEnd);

        // Records may exist but only outside the standard window: use them
        // instead of silently emitting a zero forecast.
        if (sales.isEmpty()) {
            List<DailySales> allHistory = new ArrayList<>(dailySalesRepository.findByBentoId(bento.getId()));
            allHistory.sort(java.util.Comparator.comparing(DailySales::getDate));
            if (!allHistory.isEmpty()) {
                log.warn("Bento #{} '{}': {} sales record(s) exist but are outside the {}-day window "
                                + "(latest: {}). Using the latest available history instead of a zero forecast.",
                        bento.getId(), bento.getName(), allHistory.size(),
                        properties.getHistoryWindowDays(),
                        allHistory.get(allHistory.size() - 1).getDate());
                sales = allHistory;
                outOfWindowHistoryUsed = true;
            }
        }

        if (sales.isEmpty()) {
            log.warn("Bento #{} '{}': no sales history at all; emitting 0-0 fallback with LOW confidence",
                    bento.getId(), bento.getName());
            return new DemandPrediction(predictionDate, bento, 0, 0, 0, CONFIDENCE_LOW,
                    String.format("No sales history found for %s. Record daily sales to enable the forecast.",
                            bento.getName()),
                    0, 0, generatedAt);
        }

        // Newest first, for the "most recent N available days" windows.
        List<DailySales> desc = new ArrayList<>(sales.reversed());
        List<DailySales> recent7Window = desc.stream().limit(properties.getRecentWindowDays()).toList();
        List<DailySales> recent14Window = desc.stream().limit(properties.getMediumWindowDays()).toList();
        List<DailySales> weekdayRows = sales.stream()
                .filter(record -> record.getDate().getDayOfWeek() == predictionDate.getDayOfWeek())
                .toList();

        double recentAverage = averageDemand(recent7Window);
        double mediumAverage = averageDemand(recent14Window);
        Double weekdayAverage = weekdayRows.size() >= properties.getDayOfWeekMinSamples()
                ? averageDemand(weekdayRows)
                : null;

        List<String> fragments = new ArrayList<>();
        double weightRecent = WEIGHT_RECENT;
        double weightWeekday = weekdayAverage != null ? WEIGHT_WEEKDAY : 0.0;
        double weightMedium = WEIGHT_MEDIUM;
        double totalWeight = weightRecent + weightWeekday + weightMedium;

        double base = (weightRecent * recentAverage + weightMedium * mediumAverage) / totalWeight;
        String weekdayFragment;
        if (weekdayAverage != null) {
            base += weightWeekday * weekdayAverage / totalWeight;
            weekdayFragment = String.format(Locale.US, "%s average %.1f (%d%%, %d days)",
                    weekdayName(predictionDate), weekdayAverage,
                    Math.round(weightWeekday * 100 / totalWeight), weekdayRows.size());
        } else {
            weekdayFragment = "no reliable " + weekdayName(predictionDate)
                    + " average (its weight was redistributed to the recent averages)";
        }

        // ---------- Conservative, explainable adjustments ----------
        double adjustment = 1.0;

        // Weekends: only needed when the weekday component had no data; otherwise
        // the same-weekday average already carries the weekend pattern.
        boolean weekendPrediction = isWeekend(predictionDate);
        if (weekendPrediction && weekdayAverage == null) {
            List<DailySales> weekendRows = sales.stream().filter(s -> isWeekend(s.getDate())).toList();
            List<DailySales> weekdayHistoryRows = sales.stream().filter(s -> !isWeekend(s.getDate())).toList();
            if (weekendRows.size() >= 2 && weekdayHistoryRows.size() >= 2) {
                double ratio = averageDemand(weekendRows) / Math.max(1.0, averageDemand(weekdayHistoryRows));
                ratio = clamp(ratio, WEEKEND_RATIO_MIN, WEEKEND_RATIO_MAX);
                if (Math.abs(ratio - 1.0) > 0.02) {
                    adjustment *= ratio;
                    fragments.add(String.format(Locale.US,
                            "No weekday-specific history, so the weekend balance was applied (%+.0f%%)",
                            percent(ratio)));
                }
            }
        }

        // Discounts: if this weekday is repeatedly discounted and discount days
        // sold measurably more, assume the pattern repeats, with a strict cap.
        List<DailySales> discountedWeekdays = weekdayRows.stream()
                .filter(record -> record.getDiscountApplied() > 0).toList();
        List<DailySales> regularWeekdays = weekdayRows.stream()
                .filter(record -> record.getDiscountApplied() == 0).toList();
        if (discountedWeekdays.size() >= 2 && !regularWeekdays.isEmpty()) {
            double ratio = averageDemand(discountedWeekdays) / Math.max(1.0, averageDemand(regularWeekdays));
            double factor = clamp(ratio, 1.0, DISCOUNT_FACTOR_MAX);
            if (factor > 1.01) {
                adjustment *= factor;
                fragments.add(String.format(Locale.US,
                        "Discounts are common on %ss and historically lift demand (%+.0f%%)",
                        weekdayName(predictionDate), percent(factor)));
            }
        }

        // Customer pickups / returns / relocations: small bounded nudge.
        double interactionFactor = interactionFactor(bento.getId(), predictionDate, historyEnd,
                fragments, base);
        adjustment *= interactionFactor;
        adjustment = clamp(adjustment, ADJUSTMENT_MIN, ADJUSTMENT_MAX);

        double midpoint = base * adjustment;
        int predicted = (int) Math.round(midpoint);

        // ---------- Demand range from historical variability ----------
        double mean = averageDemand(recent14Window);
        double std = sampleStdDev(recent14Window);
        long halfWidth = Math.max(
                Math.round(std * RANGE_STD_MULTIPLIER),
                Math.max(Math.round(midpoint * RANGE_MIN_RELATIVE_HALF_WIDTH), 1));

        // Weather never moves the midpoint (tomorrow's weather is unknown), but
        // observed weather sensitivity widens the range.
        halfWidth += weatherWidening(recent14Window, fragments);

        // Historical holiday uplift widens the range (the prediction date's
        // holiday status is not part of the request).
        halfWidth += holidayWidening(sales, midpoint, fragments);

        int min = Math.max(0, predicted - (int) halfWidth);
        int max = predicted + (int) halfWidth;

        long stockoutDays = sales.stream()
                .filter(record -> record.getActualDemand() != null
                        && record.getActualDemand() > record.getQuantitySold())
                .count();
        if (stockoutDays > 0) {
            fragments.add(String.format(Locale.US,
                    "Actual demand including unmet stockout demand was used for %d day(s)", stockoutDays));
        }
        if (sales.size() < properties.getRecentWindowDays()) {
            fragments.add(String.format(Locale.US,
                    "Only %d day(s) of history available, treat this forecast with caution", sales.size()));
        }
        if (outOfWindowHistoryUsed) {
            fragments.add(String.format(Locale.US,
                    "History is outside the usual %d-day window, the latest available records were used",
                    properties.getHistoryWindowDays()));
        }

        // ---------- Confidence ----------
        double coefficientOfVariation = mean > 0 ? std / mean : 0;
        String confidence;
        if (sales.size() >= 14 && weekdayAverage != null
                && coefficientOfVariation <= HIGH_CONFIDENCE_MAX_CV) {
            confidence = CONFIDENCE_HIGH;
        } else if (sales.size() >= properties.getRecentWindowDays()
                && coefficientOfVariation <= MEDIUM_CONFIDENCE_MAX_CV) {
            confidence = CONFIDENCE_MEDIUM;
        } else {
            confidence = CONFIDENCE_LOW;
        }

        String explanation = buildExplanation(bento, predictionDate, min, max, sales,
                recentAverage, mediumAverage, weekdayFragment, totalWeight, weightRecent, weightMedium,
                fragments, halfWidth);

        log.info("Bento #{} '{}': {} record(s) -> base {} (r{} {}, r{} {}, weekday {}), adjustment {}, "
                        + "halfWidth {} -> midpoint {}, range [{}-{}], confidence {}",
                bento.getId(), bento.getName(), sales.size(),
                round2(base), properties.getRecentWindowDays(), round2(recentAverage),
                properties.getMediumWindowDays(), round2(mediumAverage),
                weekdayAverage == null ? "n/a" : round2(weekdayAverage),
                round2(adjustment), halfWidth, predicted, min, max, confidence);

        int recommendedProduction = max;
        int estimatedWaste = Math.max(0, recommendedProduction - predicted);

        return new DemandPrediction(predictionDate, bento, predicted, min, max,
                confidence, explanation, recommendedProduction, estimatedWaste, generatedAt);
    }

    /**
     * Measures customer pickup momentum: compares net pickups (pickups minus
     * returns minus half the relocations) over the 3 most recent days with the
     * average over the whole lookback window. Only applied when at least 3 days
     * have both sales and interaction records, and always bounded to ±10%.
     */
    private double interactionFactor(Long bentoId, LocalDate predictionDate, LocalDate historyEnd,
                                     List<String> fragments, double base) {
        if (base <= 0) {
            return 1.0;
        }
        LocalDate from = predictionDate.minusDays(properties.getInteractionLookbackDays());

        List<CustomerInteraction> interactions = customerInteractionRepository
                .findByBentoIdAndDateBetweenOrderByDateAsc(bentoId, from, historyEnd);
        if (interactions.isEmpty()) {
            return 1.0;
        }

        Map<LocalDate, DailySales> salesByDate = new HashMap<>();
        for (DailySales record : dailySalesRepository
                .findByBentoIdAndDateBetweenOrderByDateAsc(bentoId, from, historyEnd)) {
            salesByDate.put(record.getDate(), record);
        }

        List<Double> netIntentByDay = new ArrayList<>();
        for (CustomerInteraction interaction : interactions) {
            if (!salesByDate.containsKey(interaction.getDate())) {
                continue;
            }
            netIntentByDay.add(interaction.getPickups() - interaction.getReturns()
                    - 0.5 * interaction.getRelocations());
        }
        if (netIntentByDay.size() < 3) {
            return 1.0;
        }

        double overallNet = netIntentByDay.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double recentNet = netIntentByDay.subList(Math.max(0, netIntentByDay.size() - 3), netIntentByDay.size())
                .stream().mapToDouble(Double::doubleValue).average().orElse(0);
        if (overallNet <= 0) {
            return 1.0;
        }

        double factor = clamp(recentNet / overallNet, INTERACTION_FACTOR_MIN, INTERACTION_FACTOR_MAX);
        if (Math.abs(factor - 1.0) > 0.02) {
            fragments.add(String.format(Locale.US,
                    "Customer pickups and returns show %s momentum (%+.0f%%)",
                    factor > 1.0 ? "rising" : "cooling", percent(factor)));
        }
        return factor;
    }

    private long weatherWidening(List<DailySales> window, List<String> fragments) {
        Map<String, List<Integer>> byWeather = new HashMap<>();
        for (DailySales record : window) {
            if (record.getWeather() != null) {
                byWeather.computeIfAbsent(record.getWeather(), key -> new ArrayList<>())
                        .add(record.getEffectiveDemand());
            }
        }
        List<Double> groupAverages = byWeather.values().stream()
                .filter(values -> values.size() >= 2)
                .map(values -> values.stream().mapToInt(Integer::intValue).average().orElse(0))
                .toList();
        if (groupAverages.size() < 2) {
            return 0;
        }
        double spread = groupAverages.stream().mapToDouble(Double::doubleValue).max().orElse(0)
                - groupAverages.stream().mapToDouble(Double::doubleValue).min().orElse(0);
        long widening = Math.round(spread * WEATHER_SPREAD_RANGE_SHARE);
        if (widening > 0) {
            fragments.add(String.format(Locale.US,
                    "Demand shifts by up to %.0f units between weather conditions, so the range is wider",
                    spread));
        }
        return widening;
    }

    private long holidayWidening(List<DailySales> sales, double midpoint, List<String> fragments) {
        List<DailySales> holidays = sales.stream().filter(DailySales::isHoliday).toList();
        List<DailySales> nonHolidays = sales.stream().filter(record -> !record.isHoliday()).toList();
        if (holidays.isEmpty() || nonHolidays.isEmpty()) {
            return 0;
        }
        double uplift = averageDemand(holidays) / Math.max(1.0, averageDemand(nonHolidays)) - 1.0;
        if (uplift <= 0.05) {
            return 0;
        }
        long widening = Math.round(midpoint * uplift * HOLIDAY_UPLIFT_RANGE_SHARE);
        fragments.add(String.format(Locale.US,
                "Holidays historically increased demand by %+.0f%%, adding uncertainty to the range",
                uplift * 100));
        return widening;
    }

    private String buildExplanation(Bento bento, LocalDate predictionDate, int min, int max,
                                    List<DailySales> sales, double recentAverage, double mediumAverage,
                                    String weekdayFragment, double totalWeight,
                                    double weightRecent, double weightMedium,
                                    List<String> fragments, long halfWidth) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US,
                "Recent sales and historical weekday patterns suggest demand between %d and %d units for %s.",
                min, max, weekdayName(predictionDate)));
        sb.append(String.format(Locale.US,
                " Based on %d day(s) of history: last-%d-day average %.1f (%d%%), %s, last-%d-day average %.1f (%d%%).",
                sales.size(),
                properties.getRecentWindowDays(), recentAverage, Math.round(weightRecent * 100 / totalWeight),
                weekdayFragment,
                properties.getMediumWindowDays(), mediumAverage, Math.round(weightMedium * 100 / totalWeight)));
        sb.append(String.format(Locale.US,
                " Day-to-day demand varies by about ±%d units.", halfWidth));
        for (String fragment : fragments) {
            sb.append(' ').append(fragment);
            if (!fragment.endsWith(".")) {
                sb.append('.');
            }
        }
        return sb.toString();
    }

    private double averageDemand(List<DailySales> records) {
        return records.stream().mapToInt(DailySales::getEffectiveDemand).average().orElse(Double.NaN);
    }

    private String round2(double value) {
        if (Double.isNaN(value)) {
            return "n/a";
        }
        return String.format(Locale.US, "%.2f", value);
    }

    private double sampleStdDev(List<DailySales> records) {
        if (records.size() < 2) {
            return 0.0;
        }
        double mean = averageDemand(records);
        double sumSquares = records.stream()
                .mapToDouble(record -> {
                    double diff = record.getEffectiveDemand() - mean;
                    return diff * diff;
                })
                .sum();
        return Math.sqrt(sumSquares / (records.size() - 1));
    }

    private boolean isWeekend(LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    private String weekdayName(LocalDate date) {
        String name = date.getDayOfWeek().name();
        return name.charAt(0) + name.substring(1).toLowerCase(Locale.ROOT);
    }

    private double percent(double factor) {
        return (factor - 1.0) * 100.0;
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Rows stored before the demand-range model existed carry a predicted demand
     * but a 0-0 range (back-filled column defaults). Present them as a degenerate
     * range around their stored estimate instead of showing a misleading 0-0.
     */
    private int mappedMin(DemandPrediction prediction) {
        if (prediction.getPredictedDemandMin() == 0 && prediction.getPredictedDemandMax() == 0
                && prediction.getPredictedDemand() > 0) {
            return prediction.getPredictedDemand();
        }
        return prediction.getPredictedDemandMin();
    }

    private int mappedMax(DemandPrediction prediction) {
        if (prediction.getPredictedDemandMin() == 0 && prediction.getPredictedDemandMax() == 0
                && prediction.getPredictedDemand() > 0) {
            return prediction.getPredictedDemand();
        }
        return prediction.getPredictedDemandMax();
    }

    private String mappedConfidence(DemandPrediction prediction) {
        return prediction.getConfidence() == null ? CONFIDENCE_LOW : prediction.getConfidence();
    }

    private String mappedExplanation(DemandPrediction prediction) {
        if (prediction.getExplanation() != null && !prediction.getExplanation().isBlank()) {
            return prediction.getExplanation();
        }
        if (prediction.getPredictedDemandMin() == 0 && prediction.getPredictedDemandMax() == 0
                && prediction.getPredictedDemand() > 0) {
            return "Generated by an earlier forecast version without a demand range. "
                    + "Regenerate the prediction to compute a proper range and confidence.";
        }
        return "No explanation recorded for this prediction.";
    }

    private PredictionItemResponse toItem(DemandPrediction prediction) {
        return new PredictionItemResponse(
                prediction.getBento().getId(),
                prediction.getBento().getName(),
                prediction.getPredictedDemand(),
                mappedMin(prediction),
                mappedMax(prediction),
                mappedConfidence(prediction),
                mappedExplanation(prediction),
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
                mappedMin(prediction),
                mappedMax(prediction),
                mappedConfidence(prediction),
                mappedExplanation(prediction),
                prediction.getRecommendedProduction(),
                prediction.getEstimatedWaste(),
                prediction.getGeneratedAt());
    }
}
