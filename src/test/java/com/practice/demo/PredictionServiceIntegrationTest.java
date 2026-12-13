package com.practice.demo;

import com.practice.demo.dto.PredictionItemResponse;
import com.practice.demo.dto.PredictionResponse;
import com.practice.demo.entity.Bento;
import com.practice.demo.entity.CustomerInteraction;
import com.practice.demo.entity.DailySales;
import com.practice.demo.service.PredictionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the rule-based forecasting algorithm on deterministic data sets.
 */
class PredictionServiceIntegrationTest extends ApiIntegrationTestSupport {

    @Autowired
    private PredictionService predictionService;

    private Bento bento(String name) {
        return bentoRepository.save(new Bento(name, null, 600, "Test", true));
    }

    /** Seeds one row per day: date = predictionDate.minusDays(i) for i = start..end. */
    private void seedSales(Bento bento, LocalDate predictionDate, int start, int end,
                           Function<LocalDate, Integer> demand) {
        List<DailySales> records = new ArrayList<>();
        for (int i = start; i <= end; i++) {
            LocalDate date = predictionDate.minusDays(i);
            int d = demand.apply(date);
            records.add(new DailySales(bento, date, d + 5, d, 5, 0));
        }
        dailySalesRepository.saveAll(records);
    }

    private PredictionItemResponse predict(Bento bento, LocalDate predictionDate) {
        PredictionResponse response = predictionService.generate(predictionDate);
        return response.getPredictions().stream()
                .filter(p -> p.getBentoId().equals(bento.getId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no prediction for " + bento.getName()));
    }

    @Test
    void weightedBlendUsesExact50_30_20Weights() {
        // 20 days of history, demand 40, but Tuesdays (the prediction weekday) are 70.
        // recent7 = recent14 = (2*70 + 12*40) / 14 = 44.2857, Tuesday average = 70
        // base = 0.5*44.2857 + 0.3*70 + 0.2*44.2857 = exactly 52.0
        LocalDate predictionDate = LocalDate.parse("2026-12-15"); // Tuesday
        Bento bento = bento("Blend Bento");
        seedSales(bento, predictionDate, 1, 20,
                date -> date.getDayOfWeek() == java.time.DayOfWeek.TUESDAY ? 70 : 40);

        PredictionItemResponse p = predict(bento, predictionDate);

        assertThat(p.getPredictedDemand()).isEqualTo(52);
        assertThat(p.getPredictedDemandMin()).isEqualTo(39);
        assertThat(p.getPredictedDemandMax()).isEqualTo(65);
        assertThat(p.getConfidence()).isEqualTo("MEDIUM"); // CV 0.246 > 0.20 despite full data
        assertThat(p.getExplanation()).contains("Tuesday average 70.0 (30%, 2 days)");
        assertThat(p.getPredictedDemand()).isBetween(p.getPredictedDemandMin(), p.getPredictedDemandMax());
    }

    @Test
    void missingWeekdayDataRedistributesWeights() {
        // Only 3 days of history, none on Wednesday -> weekday weight redistributed.
        // recent7 = recent14 = (36 + 33 + 30) / 3 = 33 -> predicted exactly 33
        LocalDate predictionDate = LocalDate.parse("2026-12-16"); // Wednesday
        Bento bento = bento("Sparse Bento");
        seedSales(bento, predictionDate, 1, 3,
                date -> switch (date.getDayOfWeek()) {
                    case SUNDAY -> 30;
                    case MONDAY -> 33;
                    default -> 36;
                });

        PredictionItemResponse p = predict(bento, predictionDate);

        assertThat(p.getPredictedDemand()).isEqualTo(33);
        assertThat(p.getPredictedDemandMin()).isEqualTo(30);
        assertThat(p.getPredictedDemandMax()).isEqualTo(36);
        assertThat(p.getConfidence()).isEqualTo("LOW");
        assertThat(p.getExplanation()).contains("redistributed");
        assertThat(p.getExplanation()).contains("Only 3 day(s) of history");
    }

    @Test
    void weekdayPatternsAreCaptured() {
        // Saturdays sell 60, everything else sells 40.
        // Tuesday prediction must follow the weekday pattern (base 42), not the weekend spike.
        LocalDate predictionDate = LocalDate.parse("2026-12-15"); // Tuesday
        Bento bento = bento("Weekend Lover");
        seedSales(bento, predictionDate, 1, 14,
                date -> date.getDayOfWeek() == java.time.DayOfWeek.SATURDAY ? 60 : 40);

        PredictionItemResponse p = predict(bento, predictionDate);

        // recent7 = recent14 = (2*60 + 12*40)/14 = 42.857, Tuesday avg = 40
        // base = 0.5*42.857 + 0.3*40 + 0.2*42.857 = 42
        assertThat(p.getPredictedDemand()).isEqualTo(42);
        assertThat(p.getPredictedDemand()).isLessThan(50); // far below the 60-unit Saturdays
        assertThat(p.getPredictedDemandMin()).isEqualTo(34);
        assertThat(p.getPredictedDemandMax()).isEqualTo(50);
        assertThat(p.getExplanation()).contains("Tuesday average 40.0");
    }

    @Test
    void stockoutsUseActualDemandNotQuantitySold() {
        // Sold out every day: sold 20, but actual demand 30. Forecast must use 30.
        LocalDate predictionDate = LocalDate.parse("2026-12-15"); // Tuesday
        Bento bento = bento("Sold Out Bento");
        List<DailySales> records = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            LocalDate date = predictionDate.minusDays(i);
            records.add(new DailySales(bento, date, 20, 20, 0, 0,
                    30, "Sunny", 10, false));
        }
        dailySalesRepository.saveAll(records);

        PredictionItemResponse p = predict(bento, predictionDate);

        assertThat(p.getPredictedDemand()).isEqualTo(30); // not 20
        assertThat(p.getExplanation()).contains("unmet stockout demand");
    }

    @Test
    void volatileHistoryProducesWiderRangeThanStableHistory() {
        LocalDate predictionDate = LocalDate.parse("2026-12-15"); // Tuesday
        Bento stable = bento("Stable Bento");
        seedSales(stable, predictionDate, 1, 14, date -> 40);

        Bento volatileBento = bento("Volatile Bento");
        List<DailySales> records = new ArrayList<>();
        for (int i = 14; i >= 1; i--) {
            LocalDate date = predictionDate.minusDays(i);
            int demand = i % 2 == 0 ? 50 : 30; // alternating 30/50, mean 40
            records.add(new DailySales(volatileBento, date, demand + 5, demand, 5, 0));
        }
        dailySalesRepository.saveAll(records);

        PredictionItemResponse stablePrediction = predict(stable, predictionDate);
        PredictionResponse response = predictionService.generate(predictionDate);
        PredictionItemResponse volatilePrediction = response.getPredictions().stream()
                .filter(p -> p.getBentoId().equals(volatileBento.getId()))
                .findFirst().orElseThrow();

        int stableWidth = stablePrediction.getPredictedDemandMax() - stablePrediction.getPredictedDemandMin();
        int volatileWidth = volatilePrediction.getPredictedDemandMax() - volatilePrediction.getPredictedDemandMin();
        assertThat(volatileWidth).isGreaterThan(stableWidth);
        // Stable series: std 0 -> minimum half width of 8% of 40 = 3 -> range 37..43
        assertThat(stablePrediction.getPredictedDemandMin()).isEqualTo(37);
        assertThat(stablePrediction.getPredictedDemandMax()).isEqualTo(43);
    }

    @Test
    void stableFullHistoryGivesHighConfidence() {
        LocalDate predictionDate = LocalDate.parse("2026-12-15"); // Monday
        Bento bento = bento("Reliable Bento");
        seedSales(bento, predictionDate, 1, 14, date -> 40);

        PredictionItemResponse p = predict(bento, predictionDate);

        assertThat(p.getPredictedDemand()).isEqualTo(40);
        assertThat(p.getConfidence()).isEqualTo("HIGH");
        assertThat(p.getPredictedDemandMin()).isEqualTo(37);
        assertThat(p.getPredictedDemandMax()).isEqualTo(43);
    }

    @Test
    void weekendBalanceAppliedWhenSameWeekdayHistoryIsThin() {
        // One week of history: Sunday & Saturday sell 60, the five weekdays 40.
        // Prediction date is Sunday with only ONE past Sunday -> weekend balance applied (capped +30%).
        LocalDate predictionDate = LocalDate.parse("2026-12-27"); // Sunday
        Bento bento = bento("Sunday Bento");
        seedSales(bento, predictionDate, 1, 7, date -> switch (date.getDayOfWeek()) {
            case SATURDAY, SUNDAY -> 60;
            default -> 40;
        });

        PredictionItemResponse p = predict(bento, predictionDate);

        // recent7 = 320/7 = 45.714, weekend ratio = 60/40 = 1.5 (conservatively capped at +20%)
        // adjusted = 45.714 * 1.20 = 54.86 -> 55
        assertThat(p.getPredictedDemand()).isEqualTo(55);
        assertThat(p.getPredictedDemandMin()).isEqualTo(44);
        assertThat(p.getPredictedDemandMax()).isEqualTo(66);
        assertThat(p.getConfidence()).isEqualTo("MEDIUM");
        assertThat(p.getExplanation()).contains("weekend balance");
    }

    @Test
    void recurringWeekdayDiscountLiftsPredictionConservatively() {
        // 28 days: the two older Tuesdays were discounted and sold 48;
        // the two recent Tuesdays sold 40 without discount; all other days sell 40.
        LocalDate predictionDate = LocalDate.parse("2026-12-15"); // Tuesday
        Bento bento = bento("Discount Bento");
        List<DailySales> records = new ArrayList<>();
        for (int i = 1; i <= 28; i++) {
            LocalDate date = predictionDate.minusDays(i);
            boolean olderTuesday = date.getDayOfWeek() == java.time.DayOfWeek.TUESDAY
                    && date.isBefore(LocalDate.parse("2026-12-01"));
            int demand = olderTuesday ? 48 : 40;
            double discount = olderTuesday ? 10.0 : 0.0;
            records.add(new DailySales(bento, date, demand + 5, demand, 5, discount));
        }
        dailySalesRepository.saveAll(records);

        PredictionItemResponse p = predict(bento, predictionDate);

        // base = 0.5*40 + 0.3*44 + 0.2*40 = 41.2; discount factor = 48/40 = 1.20 capped at 1.15
        // adjusted = 41.2 * 1.15 = 47.38 -> 47
        assertThat(p.getPredictedDemand()).isEqualTo(47);
        assertThat(p.getPredictedDemandMin()).isEqualTo(43);
        assertThat(p.getPredictedDemandMax()).isEqualTo(51);
        assertThat(p.getConfidence()).isEqualTo("HIGH");
        assertThat(p.getExplanation()).contains("Discounts are common on Tuesdays");
    }

    @Test
    void pickupMomentumNudgesPredictionUpward() {
        LocalDate predictionDate = LocalDate.parse("2026-12-15"); // Monday
        Bento flat = bento("Flat Pickups Bento");
        Bento rising = bento("Rising Pickups Bento");
        seedSales(flat, predictionDate, 1, 7, date -> 40);
        seedSales(rising, predictionDate, 1, 7, date -> 40);

        List<CustomerInteraction> interactions = new ArrayList<>();
        for (int i = 7; i >= 1; i--) {
            LocalDate date = predictionDate.minusDays(i);
            interactions.add(new CustomerInteraction(flat, date, 40, 0, 0));
            interactions.add(new CustomerInteraction(rising, date, i <= 3 ? 60 : 30, 0, 0));
        }
        customerInteractionRepository.saveAll(interactions);

        PredictionResponse response = predictionService.generate(predictionDate);
        PredictionItemResponse flatPrediction = response.getPredictions().stream()
                .filter(p -> p.getBentoId().equals(flat.getId())).findFirst().orElseThrow();
        PredictionItemResponse risingPrediction = response.getPredictions().stream()
                .filter(p -> p.getBentoId().equals(rising.getId())).findFirst().orElseThrow();

        assertThat(flatPrediction.getPredictedDemand()).isEqualTo(40);
        // rising: recent net 60 vs overall net 40 = 1.5 -> capped at +10% -> 44
        assertThat(risingPrediction.getPredictedDemand()).isEqualTo(44);
        assertThat(risingPrediction.getExplanation()).contains("rising momentum");
    }

    @Test
    void bentoWithoutHistoryGetsZeroFallbackRange() {
        LocalDate predictionDate = LocalDate.parse("2026-12-15");
        Bento bento = bento("Brand New Bento");

        PredictionItemResponse p = predict(bento, predictionDate);

        assertThat(p.getPredictedDemand()).isZero();
        assertThat(p.getPredictedDemandMin()).isZero();
        assertThat(p.getPredictedDemandMax()).isZero();
        assertThat(p.getConfidence()).isEqualTo("LOW");
        assertThat(p.getExplanation()).contains("No sales history");
        assertThat(p.getRecommendedProduction()).isZero();
        assertThat(p.getEstimatedWaste()).isZero();
    }

    @Test
    void historyOutsideWindowIsUsedInsteadOfSilentZero() {
        // 5 days of history, all far outside the 28-day window (60+ days back).
        LocalDate predictionDate = LocalDate.parse("2026-12-15");
        Bento bento = bento("Old Data Bento");
        seedSales(bento, predictionDate, 60, 64, date -> 25);

        PredictionItemResponse p = predict(bento, predictionDate);

        assertThat(p.getPredictedDemand()).isEqualTo(25); // not silently zero
        assertThat(p.getExplanation()).contains("outside the usual 28-day window");
        assertThat(p.getConfidence()).isEqualTo("LOW"); // sparse + stale data: LOW
    }

    @Test
    void legacyRowsWithoutRangeAreNotPresentedAsZeroZero() {
        // Simulate a prediction stored by the old single-number model:
        // min/max back-filled to 0 by the schema migration, midpoint intact.
        LocalDate predictionDate = LocalDate.parse("2026-12-15");
        Bento bento = bento("Legacy Bento");
        demandPredictionRepository.save(new com.practice.demo.entity.DemandPrediction(
                predictionDate, bento, 25, 0, 0, "LOW", null,
                27, 2, java.time.LocalDateTime.now()));

        PredictionResponse latest = predictionService.findLatest();
        PredictionItemResponse p = latest.getPredictions().get(0);

        assertThat(p.getPredictedDemand()).isEqualTo(25);
        assertThat(p.getPredictedDemandMin()).isEqualTo(25); // degenerate range, not 0-0
        assertThat(p.getPredictedDemandMax()).isEqualTo(25);
        assertThat(p.getConfidence()).isEqualTo("LOW");
        assertThat(p.getExplanation()).contains("earlier forecast version");
    }
}
