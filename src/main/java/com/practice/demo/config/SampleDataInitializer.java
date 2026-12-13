package com.practice.demo.config;

import com.practice.demo.entity.Bento;
import com.practice.demo.entity.CustomerInteraction;
import com.practice.demo.entity.DailySales;
import com.practice.demo.repository.BentoRepository;
import com.practice.demo.repository.CustomerInteractionRepository;
import com.practice.demo.repository.DailySalesRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Seeds the database with synthetic DEMO DATA for the hackathon.
 * <p>
 * This data is generated locally with a fixed random seed and is NOT real
 * supermarket data. Seeding only happens when the database has no bentos, so
 * restarting the application never creates duplicates.
 * <p>
 * Disabled by default (bento.demo-data.enabled=false): real data is imported
 * from the CSV exports by {@link CsvDataImporter} instead.
 */
@Component
@ConditionalOnProperty(name = "bento.demo-data.enabled", havingValue = "true", matchIfMissing = true)
public class SampleDataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleDataInitializer.class);

    private static final int HISTORY_DAYS = 21;
    private static final int INTERACTION_DAYS = 14;
    private static final long RANDOM_SEED = 20261213L;

    private final BentoRepository bentoRepository;
    private final DailySalesRepository dailySalesRepository;
    private final CustomerInteractionRepository customerInteractionRepository;

    public SampleDataInitializer(BentoRepository bentoRepository,
                                 DailySalesRepository dailySalesRepository,
                                 CustomerInteractionRepository customerInteractionRepository) {
        this.bentoRepository = bentoRepository;
        this.dailySalesRepository = dailySalesRepository;
        this.customerInteractionRepository = customerInteractionRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (bentoRepository.count() > 0) {
            log.info("[DEMO DATA] Database already contains bentos; skipping demo data initialization.");
            return;
        }

        log.warn("[DEMO DATA] Populating database with synthetic demo data. This is NOT real supermarket data.");

        List<Bento> bentos = bentoRepository.saveAll(List.of(
                new Bento("Chicken Bento",
                        "Grilled chicken with rice and seasonal vegetables (demo data)",
                        8.50, "Main", true),
                new Bento("Beef Bento",
                        "Teriyaki beef with rice and pickled vegetables (demo data)",
                        9.50, "Main", true),
                new Bento("Salmon Bento",
                        "Grilled salmon with rice and greens (demo data)",
                        11.00, "Premium", true),
                new Bento("Vegetarian Bento",
                        "Tofu and seasonal vegetables with rice (demo data)",
                        7.50, "Vegetarian", true),
                new Bento("Curry Bento",
                        "Japanese curry with rice and a side salad (demo data)",
                        8.00, "Main", true)));

        double[] baseDemand = {48, 36, 26, 20, 30};
        double[] weekendMultiplier = {1.30, 1.15, 0.75, 0.90, 1.40};
        double[] wasteRate = {0.08, 0.12, 0.18, 0.04, 0.22};

        Random random = new Random(RANDOM_SEED);
        LocalDate today = LocalDate.now();
        LocalDate historyEnd = today.minusDays(1);
        LocalDate historyStart = historyEnd.minusDays(HISTORY_DAYS - 1L);

        List<DailySales> salesRecords = new ArrayList<>();
        for (int i = 0; i < bentos.size(); i++) {
            Bento bento = bentos.get(i);
            for (LocalDate date = historyStart; !date.isAfter(historyEnd); date = date.plusDays(1)) {
                double multiplier = isWeekend(date) ? weekendMultiplier[i] : 1.0;
                int demand = (int) Math.round(
                        baseDemand[i] * multiplier * (0.85 + random.nextDouble() * 0.30));

                int produced;
                int sold;
                int wasted;
                if (random.nextDouble() < 0.15) {
                    produced = Math.max(0, (int) Math.round(demand * 0.90));
                    sold = produced;
                    wasted = 0;
                } else {
                    produced = (int) Math.ceil(
                            demand * (1.0 + wasteRate[i] + random.nextDouble() * 0.05));
                    sold = demand;
                    wasted = produced - sold;
                }

                double discount = 0.0;
                if (wasted > 0 && random.nextDouble() < 0.35) {
                    discount = random.nextBoolean() ? 10.0 : 20.0;
                }

                salesRecords.add(new DailySales(bento, date, produced, sold, wasted, discount));
            }
        }
        dailySalesRepository.saveAll(salesRecords);

        List<CustomerInteraction> interactionRecords = new ArrayList<>();
        LocalDate interactionStart = today.minusDays(INTERACTION_DAYS);
        for (Bento bento : bentos) {
            for (LocalDate date = interactionStart; !date.isAfter(historyEnd); date = date.plusDays(1)) {
                int pickups = 3 + random.nextInt(12);
                int returns = random.nextDouble() < 0.35 ? random.nextInt(4) : 0;
                int relocations = random.nextDouble() < 0.25 ? random.nextInt(3) : 0;
                interactionRecords.add(new CustomerInteraction(bento, date, pickups, returns, relocations));
            }
        }
        customerInteractionRepository.saveAll(interactionRecords);

        log.warn("[DEMO DATA] Inserted {} bentos, {} daily sales records and {} interaction records.",
                bentos.size(), salesRecords.size(), interactionRecords.size());
    }

    private boolean isWeekend(LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
    }
}