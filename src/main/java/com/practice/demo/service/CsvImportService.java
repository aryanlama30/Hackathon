package com.practice.demo.service;

import com.practice.demo.entity.Bento;
import com.practice.demo.entity.CustomerInteraction;
import com.practice.demo.entity.DailySales;
import com.practice.demo.repository.BentoRepository;
import com.practice.demo.repository.CustomerInteractionRepository;
import com.practice.demo.repository.DailySalesRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Imports the real supermarket CSV exports (bento catalog, daily sales,
 * customer interactions) into the existing database.
 * <p>
 * The import is idempotent: existing products are matched by name and
 * existing sales / interaction records are matched by (bento, date), so
 * re-running the import never creates duplicates and never deletes or
 * overwrites existing records.
 */
@Service
public class CsvImportService {

    private static final Logger log = LoggerFactory.getLogger(CsvImportService.class);

    private static final int SALES_EXPECTED_COLUMNS = 15;

    private final BentoRepository bentoRepository;
    private final DailySalesRepository dailySalesRepository;
    private final CustomerInteractionRepository customerInteractionRepository;

    public CsvImportService(BentoRepository bentoRepository,
                            DailySalesRepository dailySalesRepository,
                            CustomerInteractionRepository customerInteractionRepository) {
        this.bentoRepository = bentoRepository;
        this.dailySalesRepository = dailySalesRepository;
        this.customerInteractionRepository = customerInteractionRepository;
    }

    /** Per-file import outcome for logging and testing. */
    public record FileImportResult(String file, int dataRows, int imported, int skipped, int failed) {
    }

    public record ImportSummary(FileImportResult bentos, FileImportResult sales,
                                FileImportResult interactions) {
        public int totalImported() {
            return bentos.imported() + sales.imported() + interactions.imported();
        }
    }

    /** Imports all three CSV files in dependency order: bentos, sales, interactions. */
    @Transactional
    public ImportSummary importAll(Path bentosCsv, Path salesCsv, Path interactionsCsv) {
        FileImportResult bentos = importBentos(bentosCsv);
        Map<Integer, String> csvIdToName = readBentoIdToNameMap(bentosCsv);
        FileImportResult sales = importSales(salesCsv);
        FileImportResult interactions = importInteractions(interactionsCsv, csvIdToName);

        log.info("[CSV IMPORT] done: {} new records imported in total "
                        + "(bentos: {}, sales: {}, interactions: {}). Existing records were preserved.",
                bentos.imported() + sales.imported() + interactions.imported(),
                bentos.imported(), sales.imported(), interactions.imported());
        return new ImportSummary(bentos, sales, interactions);
    }

    /**
     * Imports the bento catalog. A bento row is skipped when a bento with the
     * same name (case-insensitive) already exists.
     * Expected header: bento_id,bento_name,category,price,active
     */
    @Transactional
    public FileImportResult importBentos(Path csv) {
        List<String[]> rows = readRows(csv);
        if (rows == null) {
            return new FileImportResult(fileName(csv), 0, 0, 0, 0);
        }

        int imported = 0;
        int skipped = 0;
        int failed = 0;
        for (String[] cols : rows) {
            try {
                if (cols.length < 5) {
                    throw new IllegalArgumentException("expected at least 5 columns, got " + cols.length);
                }
                String name = requireText(cols[1], "bento_name");
                String category = requireText(cols[2], "category");
                double price = Double.parseDouble(requireText(cols[3], "price"));
                boolean active = Boolean.parseBoolean(cols[4].trim());

                if (bentoRepository.findByNameIgnoreCase(name).isPresent()) {
                    skipped++;
                    continue;
                }
                bentoRepository.save(new Bento(name, null, price, category, active));
                imported++;
            } catch (RuntimeException ex) {
                failed++;
                log.warn("[CSV IMPORT] {}: skipping invalid bento row [{}]: {}",
                        fileName(csv), String.join(",", cols), ex.getMessage());
            }
        }

        FileImportResult result = new FileImportResult(fileName(csv), rows.size(), imported, skipped, failed);
        logResult("bento products", result);
        return result;
    }

    /**
     * Imports daily sales. A row is skipped when a sales record for the same
     * bento and date already exists, so duplicate imports are impossible.
     * Expected header: date,bento_id,bento_name,category,price,day_of_week,
     * is_weekend,weather,temperature,is_holiday,discount_percent,
     * quantity_produced,quantity_sold,quantity_wasted,actual_demand
     */
    @Transactional
    public FileImportResult importSales(Path csv) {
        List<String[]> rows = readRows(csv);
        if (rows == null) {
            return new FileImportResult(fileName(csv), 0, 0, 0, 0);
        }

        int imported = 0;
        int skipped = 0;
        int failed = 0;
        List<DailySales> batch = new ArrayList<>();
        // Tracks keys accepted in this batch so duplicates inside one file are
        // also skipped (existence queries only see previously persisted rows).
        Set<String> seenKeys = new HashSet<>();
        for (String[] cols : rows) {
            try {
                if (cols.length == SALES_EXPECTED_COLUMNS - 1) {
                    // Known data-quality quirk: a row lost the temperature value
                    // (e.g. "Rainy,5" mangled to "R5"). Re-align by inserting an
                    // empty temperature placeholder instead of dropping the row.
                    log.warn("[CSV IMPORT] {}: repairing row with {} instead of {} columns: [{}]",
                            fileName(csv), cols.length, SALES_EXPECTED_COLUMNS, String.join(",", cols));
                    cols = insertAt(cols, 8, "");
                }
                if (cols.length != SALES_EXPECTED_COLUMNS) {
                    throw new IllegalArgumentException(
                            "expected " + SALES_EXPECTED_COLUMNS + " columns, got " + cols.length);
                }

                LocalDate date = LocalDate.parse(requireText(cols[0], "date"));
                String bentoName = requireText(cols[2], "bento_name");
                Optional<Bento> bento = bentoRepository.findByNameIgnoreCase(bentoName);
                if (bento.isEmpty()) {
                    throw new IllegalArgumentException("unknown bento '" + bentoName + "'");
                }
                if (!seenKeys.add(bento.get().getId() + "|" + date)
                        || dailySalesRepository.existsByBentoIdAndDate(bento.get().getId(), date)) {
                    skipped++;
                    continue;
                }

                String weather = normalizeWeather(cols[7]);
                Integer temperature = parseOptionalInt(cols[8]);
                boolean holiday = "1".equals(cols[9].trim());
                double discount = parseDoubleOrZero(cols[10]);
                int produced = Integer.parseInt(requireText(cols[11], "quantity_produced"));
                int sold = Integer.parseInt(requireText(cols[12], "quantity_sold"));
                int wasted = Integer.parseInt(requireText(cols[13], "quantity_wasted"));
                Integer actualDemand = parseOptionalInt(cols[14]);

                batch.add(new DailySales(bento.get(), date, produced, sold, wasted, discount,
                        actualDemand, weather, temperature, holiday));
                imported++;
            } catch (DateTimeParseException | IllegalArgumentException ex) {
                failed++;
                log.warn("[CSV IMPORT] {}: skipping invalid sales row [{}]: {}",
                        fileName(csv), String.join(",", cols), ex.getMessage());
            }
        }
        dailySalesRepository.saveAll(batch);

        FileImportResult result = new FileImportResult(fileName(csv), rows.size(), imported, skipped, failed);
        logResult("daily sales", result);
        return result;
    }

    /**
     * Imports customer interactions. The interactions CSV has no bento name
     * column, so rows are resolved through the bento_id -> bento_name mapping
     * taken from the bento catalog CSV. A row is skipped when an interaction
     * record for the same bento and date already exists.
     * Expected header: date,bento_id,pickups,returns,relocations
     */
    @Transactional
    public FileImportResult importInteractions(Path csv, Map<Integer, String> csvIdToName) {
        List<String[]> rows = readRows(csv);
        if (rows == null) {
            return new FileImportResult(fileName(csv), 0, 0, 0, 0);
        }

        int imported = 0;
        int skipped = 0;
        int failed = 0;
        List<CustomerInteraction> batch = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();
        for (String[] cols : rows) {
            try {
                if (cols.length != 5) {
                    throw new IllegalArgumentException("expected 5 columns, got " + cols.length);
                }
                LocalDate date = LocalDate.parse(requireText(cols[0], "date"));
                int csvBentoId = Integer.parseInt(requireText(cols[1], "bento_id"));
                String bentoName = csvIdToName.get(csvBentoId);
                if (bentoName == null) {
                    throw new IllegalArgumentException("no bento catalog entry for bento_id " + csvBentoId);
                }
                Optional<Bento> bento = bentoRepository.findByNameIgnoreCase(bentoName);
                if (bento.isEmpty()) {
                    throw new IllegalArgumentException("unknown bento '" + bentoName + "'");
                }
                if (!seenKeys.add(bento.get().getId() + "|" + date)
                        || customerInteractionRepository.existsByBentoIdAndDate(bento.get().getId(), date)) {
                    skipped++;
                    continue;
                }

                int pickups = Integer.parseInt(requireText(cols[2], "pickups"));
                int returns = Integer.parseInt(requireText(cols[3], "returns"));
                int relocations = Integer.parseInt(requireText(cols[4], "relocations"));
                batch.add(new CustomerInteraction(bento.get(), date, pickups, returns, relocations));
                imported++;
            } catch (DateTimeParseException | IllegalArgumentException ex) {
                failed++;
                log.warn("[CSV IMPORT] {}: skipping invalid interaction row [{}]: {}",
                        fileName(csv), String.join(",", cols), ex.getMessage());
            }
        }
        customerInteractionRepository.saveAll(batch);

        FileImportResult result = new FileImportResult(fileName(csv), rows.size(), imported, skipped, failed);
        logResult("customer interactions", result);
        return result;
    }

    /** Builds the CSV bento_id -> bento_name lookup used by the sales/interactions files. */
    public Map<Integer, String> readBentoIdToNameMap(Path bentosCsv) {
        Map<Integer, String> map = new HashMap<>();
        List<String[]> rows = readRows(bentosCsv);
        if (rows == null) {
            return map;
        }
        for (String[] cols : rows) {
            if (cols.length >= 2) {
                try {
                    map.put(Integer.parseInt(cols[0].trim()), cols[1].trim());
                } catch (NumberFormatException ignored) {
                    // skip rows without a numeric bento id
                }
            }
        }
        return map;
    }

    private List<String[]> readRows(Path csv) {
        if (csv == null || !Files.isRegularFile(csv)) {
            log.warn("[CSV IMPORT] file not found, nothing imported: {}", csv);
            return null;
        }
        try {
            List<String> lines = Files.readAllLines(csv, StandardCharsets.UTF_8);
            List<String[]> rows = new ArrayList<>();
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                rows.add(trimmed.split(",", -1));
            }
            // First row is the header (first column is never numeric in these exports).
            if (!rows.isEmpty() && !isNumeric(rows.get(0)[0])) {
                rows.remove(0);
            }
            return rows;
        } catch (IOException ex) {
            log.warn("[CSV IMPORT] could not read {}: {}", csv, ex.getMessage());
            return null;
        }
    }

    private void logResult(String what, FileImportResult result) {
        log.info("[CSV IMPORT] {}: {} data rows -> {} imported, {} skipped (already present), {} failed.",
                result.file(), result.dataRows(), result.imported(), result.skipped(), result.failed());
    }

    private String normalizeWeather(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "sunny" -> "Sunny";
            case "cloudy" -> "Cloudy";
            case "rainy" -> "Rainy";
            case "snow" -> "Snow";
            default -> null; // unrecognized / corrupted value: store as unknown
        };
    }

    private Integer parseOptionalInt(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        return Integer.valueOf(value);
    }

    private double parseDoubleOrZero(String raw) {
        String value = raw == null ? "" : raw.trim();
        return value.isEmpty() ? 0.0 : Double.parseDouble(value);
    }

    private String requireText(String raw, String column) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("missing value for " + column);
        }
        return value;
    }

    private boolean isNumeric(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            Double.parseDouble(value.trim());
            return true;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private String[] insertAt(String[] source, int index, String value) {
        String[] result = new String[source.length + 1];
        System.arraycopy(source, 0, result, 0, index);
        result[index] = value;
        System.arraycopy(source, index, result, index + 1, source.length - index);
        return result;
    }

    private String fileName(Path path) {
        return path == null ? "<none>" : path.getFileName().toString();
    }
}
