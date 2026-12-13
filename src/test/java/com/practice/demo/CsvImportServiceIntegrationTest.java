package com.practice.demo;

import com.practice.demo.entity.Bento;
import com.practice.demo.entity.DailySales;
import com.practice.demo.service.CsvImportService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CsvImportServiceIntegrationTest extends ApiIntegrationTestSupport {

    @Autowired
    private CsvImportService csvImportService;

    @TempDir
    Path tempDir;

    private Path writeCsv(String fileName, String content) throws IOException {
        Path file = tempDir.resolve(fileName);
        Files.writeString(file, content);
        return file;
    }

    @Test
    void importBentosImportsNewAndSkipsExisting() throws Exception {
        bentoRepository.save(new Bento("Chicken Bento", "Existing record kept", 8.5, "Main", true));

        Path csv = writeCsv("bentos.csv", """
                bento_id,bento_name,category,price,active
                1,Chicken Bento,Chicken,650,true
                2,Karaage Bento,Chicken,600,true
                3,Old Bento,Pork,700,false
                """);

        CsvImportService.FileImportResult first = csvImportService.importBentos(csv);

        assertThat(first.dataRows()).isEqualTo(3);
        assertThat(first.imported()).isEqualTo(2);   // Karaage + Old Bento
        assertThat(first.skipped()).isEqualTo(1);    // Chicken already exists
        assertThat(first.failed()).isZero();
        assertThat(bentoRepository.count()).isEqualTo(3);
        // Existing bento must not be overwritten by the CSV row
        Bento chicken = bentoRepository.findByNameIgnoreCase("Chicken Bento").orElseThrow();
        assertThat(chicken.getDescription()).isEqualTo("Existing record kept");
        assertThat(chicken.getCategory()).isEqualTo("Main");
        // New bentos correctly mapped (incl. inactive flag)
        Bento old = bentoRepository.findByNameIgnoreCase("Old Bento").orElseThrow();
        assertThat(old.isActive()).isFalse();
        assertThat(old.getPrice()).isEqualTo(700.0);

        // Second import: everything is skipped, nothing duplicated
        CsvImportService.FileImportResult second = csvImportService.importBentos(csv);
        assertThat(second.imported()).isZero();
        assertThat(second.skipped()).isEqualTo(3);
        assertThat(bentoRepository.count()).isEqualTo(3);
    }

    @Test
    void importSalesMapsByNameAndPreventsDuplicates() throws Exception {
        Bento chicken = bentoRepository.save(new Bento("Chicken Bento", null, 650, "Chicken", true));

        Path csv = writeCsv("bento_sales.csv", """
                date,bento_id,bento_name,category,price,day_of_week,is_weekend,weather,temperature,is_holiday,discount_percent,quantity_produced,quantity_sold,quantity_wasted,actual_demand
                2026-12-01,1,Chicken Bento,Chicken,650,Tuesday,0,Sunny,11,0,0,50,36,14,36
                2026-12-02,1,Chicken Bento,Chicken,650,Wednesday,0,Cloudy,9,0,0,38,38,0,39
                2026-12-02,1,Chicken Bento,Chicken,650,Wednesday,0,Cloudy,9,0,0,38,38,0,39
                2026-12-05,1,CHICKEN BENTO,Chicken,650,Saturday,1,Cloudy,8,0,15,48,38,0,46
                """);

        CsvImportService.FileImportResult result = csvImportService.importSales(csv);

        // 2026-12-02 appears twice in the file: the second occurrence is a duplicate
        assertThat(result.dataRows()).isEqualTo(4);
        assertThat(result.imported()).isEqualTo(3);
        assertThat(result.skipped()).isEqualTo(1);
        assertThat(result.failed()).isZero();
        assertThat(dailySalesRepository.findByBentoId(chicken.getId())).hasSize(3);

        // Field mapping: weather/discount/actual demand are persisted
        DailySales stockoutDay = dailySalesRepository
                .findByBentoIdAndDateBetweenOrderByDateAsc(chicken.getId(),
                        java.time.LocalDate.parse("2026-12-05"), java.time.LocalDate.parse("2026-12-05"))
                .get(0);
        assertThat(stockoutDay.getActualDemand()).isEqualTo(46);
        assertThat(stockoutDay.getEffectiveDemand()).isEqualTo(46);
        assertThat(stockoutDay.getDiscountApplied()).isEqualTo(15.0);
        assertThat(stockoutDay.getWeather()).isEqualTo("Cloudy");
        assertThat(stockoutDay.getTemperature()).isEqualTo(8);
        assertThat(stockoutDay.isHoliday()).isFalse();

        // Re-import is fully idempotent
        CsvImportService.FileImportResult second = csvImportService.importSales(csv);
        assertThat(second.imported()).isZero();
        assertThat(second.skipped()).isEqualTo(4);
        assertThat(dailySalesRepository.findByBentoId(chicken.getId())).hasSize(3);
    }

    @Test
    void importSalesRepairsShortRowsAndRejectsUnknownBentos() throws Exception {
        Bento tonkatsu = bentoRepository.save(new Bento("Tonkatsu Bento", null, 750, "Pork", true));

        Path csv = writeCsv("bento_sales.csv", """
                date,bento_id,bento_name,category,price,day_of_week,is_weekend,weather,temperature,is_holiday,discount_percent,quantity_produced,quantity_sold,quantity_wasted,actual_demand
                2026-12-14,4,Tonkatsu Bento,Pork,750,Monday,0,R5,0,0,21,21,0,24
                2026-12-14,4,Phantom Bento,Pork,750,Monday,0,Rainy,5,0,0,21,21,0,24
                2026-12-14,4,Tonkatsu Bento,Pork,750,Monday,0,Rainy,5,0,0,21,0
                """);

        CsvImportService.FileImportResult result = csvImportService.importSales(csv);

        assertThat(result.imported()).isEqualTo(1);  // the repaired 14-column row
        assertThat(result.failed()).isEqualTo(2);    // unknown bento + invalid row
        assertThat(result.skipped()).isZero();

        DailySales repaired = dailySalesRepository.findByBentoId(tonkatsu.getId()).get(0);
        assertThat(repaired.getQuantityProduced()).isEqualTo(21);
        assertThat(repaired.getQuantitySold()).isEqualTo(21);
        assertThat(repaired.getActualDemand()).isEqualTo(24);
        assertThat(repaired.getWeather()).isNull();       // corrupted value not stored
        assertThat(repaired.getTemperature()).isNull();   // lost in the source file
    }

    @Test
    void importInteractionsUsesBentoIdMapAndPreventsDuplicates() throws Exception {
        Bento chicken = bentoRepository.save(new Bento("Chicken Bento", null, 650, "Chicken", true));

        Path bentosCsv = writeCsv("bentos.csv", """
                bento_id,bento_name,category,price,active
                1,Chicken Bento,Chicken,650,true
                """);
        Map<Integer, String> idMap = csvImportService.readBentoIdToNameMap(bentosCsv);
        assertThat(idMap).containsEntry(1, "Chicken Bento");

        Path interactionsCsv = writeCsv("bento_interactions.csv", """
                date,bento_id,pickups,returns,relocations
                2026-12-01,1,37,1,0
                2026-12-02,1,43,4,1
                2026-12-05,9,11,0,0
                """);

        CsvImportService.FileImportResult result =
                csvImportService.importInteractions(interactionsCsv, idMap);

        assertThat(result.imported()).isEqualTo(2);
        assertThat(result.failed()).isEqualTo(1); // no catalog entry for bento_id 9
        assertThat(customerInteractionRepository.findByBentoId(chicken.getId())).hasSize(2);

        CsvImportService.FileImportResult second =
                csvImportService.importInteractions(interactionsCsv, idMap);
        assertThat(second.imported()).isZero();
        assertThat(second.skipped()).isEqualTo(2);
        assertThat(customerInteractionRepository.findByBentoId(chicken.getId())).hasSize(2);
    }

    @Test
    void importAllRunsInDependencyOrder() throws Exception {
        Path bentosCsv = writeCsv("bentos.csv", """
                bento_id,bento_name,category,price,active
                1,Chicken Bento,Chicken,650,true
                """);
        Path salesCsv = writeCsv("bento_sales.csv", """
                date,bento_id,bento_name,category,price,day_of_week,is_weekend,weather,temperature,is_holiday,discount_percent,quantity_produced,quantity_sold,quantity_wasted,actual_demand
                2026-12-01,1,Chicken Bento,Chicken,650,Tuesday,0,Sunny,11,0,0,50,36,14,36
                """);
        Path interactionsCsv = writeCsv("bento_interactions.csv", """
                date,bento_id,pickups,returns,relocations
                2026-12-01,1,37,1,0
                """);

        CsvImportService.ImportSummary summary =
                csvImportService.importAll(bentosCsv, salesCsv, interactionsCsv);

        assertThat(summary.totalImported()).isEqualTo(3);
        assertThat(bentoRepository.count()).isEqualTo(1);
        assertThat(dailySalesRepository.count()).isEqualTo(1);
        assertThat(customerInteractionRepository.count()).isEqualTo(1);
    }

    @Test
    void missingCsvFileDoesNotFail() {
        CsvImportService.FileImportResult result =
                csvImportService.importBentos(tempDir.resolve("does-not-exist.csv"));
        assertThat(result.imported()).isZero();
        assertThat(result.dataRows()).isZero();
    }
}
