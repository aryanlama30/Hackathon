package com.practice.demo;

import com.practice.demo.entity.Bento;
import com.practice.demo.entity.DailySales;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DailySalesApiIntegrationTest extends ApiIntegrationTestSupport {

    private Bento bento;
    private final LocalDate salesDate = LocalDate.now().minusDays(1);

    @BeforeEach
    void setUp() {
        bento = bentoRepository.save(new Bento("Chicken Bento", "Demo", 10.0, "Main", true));
    }

    @Test
    void createValidSalesReturns201() throws Exception {
        String body = """
                {
                  "bentoId": %d,
                  "date": "%s",
                  "quantityProduced": 50,
                  "quantitySold": 42,
                  "quantityWasted": 8,
                  "discountApplied": 10
                }
                """.formatted(bento.getId(), salesDate);

        mockMvc.perform(post("/api/sales")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bentoId").value(bento.getId()))
                .andExpect(jsonPath("$.bentoName").value("Chicken Bento"))
                .andExpect(jsonPath("$.date").value(salesDate.toString()))
                .andExpect(jsonPath("$.quantityProduced").value(50))
                .andExpect(jsonPath("$.quantitySold").value(42))
                .andExpect(jsonPath("$.quantityWasted").value(8))
                .andExpect(jsonPath("$.discountApplied").value(10.0));
    }

    @Test
    void soldPlusWastedCannotExceedProduced() throws Exception {
        String body = """
                {
                  "bentoId": %d,
                  "date": "%s",
                  "quantityProduced": 10,
                  "quantitySold": 8,
                  "quantityWasted": 5,
                  "discountApplied": 0
                }
                """.formatted(bento.getId(), salesDate);

        mockMvc.perform(post("/api/sales")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("cannot exceed quantityProduced")));
    }

    @Test
    void negativeQuantitiesAreRejected() throws Exception {
        String body = """
                {
                  "bentoId": %d,
                  "date": "%s",
                  "quantityProduced": -1,
                  "quantitySold": -2,
                  "quantityWasted": 0
                }
                """.formatted(bento.getId(), salesDate);

        mockMvc.perform(post("/api/sales")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.quantityProduced").exists())
                .andExpect(jsonPath("$.fieldErrors.quantitySold").exists());
    }

    @Test
    void unknownBentoReturns404() throws Exception {
        String body = """
                {
                  "bentoId": 9999,
                  "date": "%s",
                  "quantityProduced": 10,
                  "quantitySold": 8,
                  "quantityWasted": 2
                }
                """.formatted(salesDate);

        mockMvc.perform(post("/api/sales")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("Bento not found")));
    }

    @Test
    void getSalesFiltersByDate() throws Exception {
        LocalDate otherDate = salesDate.minusDays(1);
        dailySalesRepository.saveAll(List.of(
                new DailySales(bento, salesDate, 20, 18, 2, 0),
                new DailySales(bento, otherDate, 30, 25, 5, 10)));

        mockMvc.perform(get("/api/sales"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/sales").param("date", salesDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].date").value(salesDate.toString()));
    }

    @Test
    void invalidDateQueryReturns400() throws Exception {
        mockMvc.perform(get("/api/sales").param("date", "14-12-2026"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void summaryAggregatesTotalsAndRevenue() throws Exception {
        LocalDate dayOne = salesDate.minusDays(1);
        dailySalesRepository.saveAll(List.of(
                new DailySales(bento, dayOne, 50, 40, 10, 0),
                new DailySales(bento, salesDate, 30, 30, 0, 10)));

        mockMvc.perform(get("/api/sales/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProduced").value(80))
                .andExpect(jsonPath("$.totalSold").value(70))
                .andExpect(jsonPath("$.totalWasted").value(10))
                .andExpect(jsonPath("$.wastePercentage").value(12.5))
                .andExpect(jsonPath("$.totalRecords").value(2))
                .andExpect(jsonPath("$.totalRevenue").value(670.0));
    }
}