package com.practice.demo;

import com.jayway.jsonpath.JsonPath;
import com.practice.demo.entity.Bento;
import com.practice.demo.entity.CustomerInteraction;
import com.practice.demo.entity.DailySales;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PredictionApiIntegrationTest extends ApiIntegrationTestSupport {

    private final LocalDate predictionDate = LocalDate.now().plusDays(1);

    private Bento chicken;
    private Bento beef;

    @BeforeEach
    void setUp() {
        chicken = bentoRepository.save(new Bento("Chicken Bento", "Demo", 8.5, "Main", true));
        beef = bentoRepository.save(new Bento("Beef Bento", "Demo", 9.5, "Main", true));

        seedSales(chicken, 35, 55, 5);
        seedSales(beef, 20, 26, 3);

        List<CustomerInteraction> interactions = new ArrayList<>();
        for (int i = 1; i <= 7; i++) {
            interactions.add(new CustomerInteraction(
                    chicken, predictionDate.minusDays(i), 10, 1, 0));
        }
        customerInteractionRepository.saveAll(interactions);
    }

    private void seedSales(Bento bento, int weekdaySold, int weekendSold, int waste) {
        List<DailySales> records = new ArrayList<>();
        for (int i = 21; i >= 1; i--) {
            LocalDate date = predictionDate.minusDays(i);
            boolean weekend = date.getDayOfWeek() == DayOfWeek.SATURDAY
                    || date.getDayOfWeek() == DayOfWeek.SUNDAY;
            int sold = weekend ? weekendSold : weekdaySold;
            records.add(new DailySales(bento, date, sold + waste, sold, waste, 0));
        }
        dailySalesRepository.saveAll(records);
    }

    @Test
    void generateReturnsExactStructureAndPersistsPredictions() throws Exception {
        String body = """
                {
                  "predictionDate": "%s"
                }
                """.formatted(predictionDate);

        MvcResult result = mockMvc.perform(post("/api/predictions/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictionDate").value(predictionDate.toString()))
                .andExpect(jsonPath("$.predictions", hasSize(2)))
                .andExpect(jsonPath("$.predictions[0].bentoId").isNumber())
                .andExpect(jsonPath("$.predictions[0].bentoName").isString())
                .andExpect(jsonPath("$.predictions[0].predictedDemand").isNumber())
                .andExpect(jsonPath("$.predictions[0].predictedDemandMin").isNumber())
                .andExpect(jsonPath("$.predictions[0].predictedDemandMax").isNumber())
                .andExpect(jsonPath("$.predictions[0].confidence").isString())
                .andExpect(jsonPath("$.predictions[0].explanation").isString())
                .andExpect(jsonPath("$.predictions[0].recommendedProduction").isNumber())
                .andExpect(jsonPath("$.predictions[0].estimatedWaste").isNumber())
                .andReturn();

        String json = result.getResponse().getContentAsString();
        List<Integer> predicted = JsonPath.read(json, "$.predictions[*].predictedDemand");
        List<Integer> predictedMin = JsonPath.read(json, "$.predictions[*].predictedDemandMin");
        List<Integer> predictedMax = JsonPath.read(json, "$.predictions[*].predictedDemandMax");
        List<String> confidence = JsonPath.read(json, "$.predictions[*].confidence");
        List<String> explanation = JsonPath.read(json, "$.predictions[*].explanation");
        List<Integer> recommended = JsonPath.read(json, "$.predictions[*].recommendedProduction");
        List<Integer> waste = JsonPath.read(json, "$.predictions[*].estimatedWaste");

        for (int i = 0; i < predicted.size(); i++) {
            assertThat(predicted.get(i)).isGreaterThan(0);
            // demand range envelopes the midpoint estimate and is non-trivial
            assertThat(predictedMin.get(i)).isLessThanOrEqualTo(predicted.get(i));
            assertThat(predictedMax.get(i)).isGreaterThanOrEqualTo(predicted.get(i));
            assertThat(predictedMax.get(i)).isGreaterThan(predictedMin.get(i));
            assertThat(confidence.get(i)).isIn("LOW", "MEDIUM", "HIGH");
            assertThat(explanation.get(i)).isNotBlank();
            assertThat(recommended.get(i)).isGreaterThanOrEqualTo(predicted.get(i));
            assertThat(waste.get(i)).isEqualTo(recommended.get(i) - predicted.get(i));
        }

        mockMvc.perform(get("/api/predictions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].predictedDemandMin").isNumber())
                .andExpect(jsonPath("$[0].predictedDemandMax").isNumber())
                .andExpect(jsonPath("$[0].confidence").isString())
                .andExpect(jsonPath("$[0].explanation").isString());

        mockMvc.perform(get("/api/predictions/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictionDate").value(predictionDate.toString()))
                .andExpect(jsonPath("$.predictions", hasSize(2)))
                .andExpect(jsonPath("$.predictions[0].predictedDemandMin").isNumber())
                .andExpect(jsonPath("$.predictions[0].predictedDemandMax").isNumber())
                .andExpect(jsonPath("$.predictions[0].confidence").isString())
                .andExpect(jsonPath("$.predictions[0].explanation").isString());
    }

    @Test
    void regeneratingSameDateDoesNotCreateDuplicates() throws Exception {
        String body = """
                {
                  "predictionDate": "%s"
                }
                """.formatted(predictionDate);

        mockMvc.perform(post("/api/predictions/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/predictions/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/predictions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void inactiveBentosAreNotPredicted() throws Exception {
        Bento inactive = bentoRepository.save(new Bento("Retired Bento", "Demo", 5.0, "Main", false));
        dailySalesRepository.save(new DailySales(
                inactive, predictionDate.minusDays(1), 10, 8, 2, 0));

        String body = """
                {
                  "predictionDate": "%s"
                }
                """.formatted(predictionDate);

        mockMvc.perform(post("/api/predictions/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictions", hasSize(2)))
                .andExpect(jsonPath("$.predictions[?(@.bentoName == 'Retired Bento')]", hasSize(0)));
    }

    @Test
    void bentoWithoutHistoryGetsZeroPrediction() throws Exception {
        Bento fresh = bentoRepository.save(new Bento("Fresh Bento", "Demo", 7.0, "Main", true));

        String body = """
                {
                  "predictionDate": "%s"
                }
                """.formatted(predictionDate);

        MvcResult result = mockMvc.perform(post("/api/predictions/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();

        String json = result.getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(json, "$.predictions[*].bentoId");
        int index = ids.indexOf(fresh.getId().intValue());
        assertThat(index).isGreaterThanOrEqualTo(0);

        Number predicted = JsonPath.read(json, "$.predictions[" + index + "].predictedDemand");
        Number recommended = JsonPath.read(json, "$.predictions[" + index + "].recommendedProduction");
        Number waste = JsonPath.read(json, "$.predictions[" + index + "].estimatedWaste");
        assertThat(predicted.intValue()).isZero();
        assertThat(recommended.intValue()).isZero();
        assertThat(waste.intValue()).isZero();
    }

    @Test
    void latestWithoutPredictionsReturns404() throws Exception {
        mockMvc.perform(get("/api/predictions/latest"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(is("No predictions have been generated yet. "
                        + "Call POST /api/predictions/generate first.")));
    }

    @Test
    void missingPredictionDateReturns400() throws Exception {
        mockMvc.perform(post("/api/predictions/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.predictionDate").exists());
    }

    @Test
    void invalidPredictionDateReturns400() throws Exception {
        mockMvc.perform(post("/api/predictions/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"predictionDate\": \"15/12/2026\"}"))
                .andExpect(status().isBadRequest());
    }
}