package com.practice.demo.config;

import com.practice.demo.service.CsvImportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/**
 * Imports the real supermarket CSV exports into the existing database at
 * startup. Runs after any other seeders and never deletes or recreates the
 * database: rows that are already present are skipped, so restarting the
 * application does not create duplicates.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
@ConditionalOnProperty(name = "bento.csv-import.enabled", havingValue = "true", matchIfMissing = true)
public class CsvDataImporter implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(CsvDataImporter.class);

    private final CsvImportService csvImportService;
    private final CsvImportProperties properties;

    public CsvDataImporter(CsvImportService csvImportService, CsvImportProperties properties) {
        this.csvImportService = csvImportService;
        this.properties = properties;
    }

    @Override
    public void run(String... args) {
        log.info("[CSV IMPORT] Starting CSV import (existing records are preserved)...");
        CsvImportService.ImportSummary summary = csvImportService.importAll(
                Path.of(properties.getBentosFile()),
                Path.of(properties.getSalesFile()),
                Path.of(properties.getInteractionsFile()));
        log.info("[CSV IMPORT] Finished. Imported {} new records total.", summary.totalImported());
    }
}
