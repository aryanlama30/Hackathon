package com.practice.demo;

import com.practice.demo.entity.Bento;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CustomerInteractionApiIntegrationTest extends ApiIntegrationTestSupport {

    private Bento bento;
    private final LocalDate interactionDate = LocalDate.now().minusDays(1);

    @BeforeEach
    void setUp() {
        bento = bentoRepository.save(new Bento("Chicken Bento", "Demo", 8.5, "Main", true));
    }

    @Test
    void createAndListInteractions() throws Exception {
        String body = """
                {
                  "bentoId": %d,
                  "date": "%s",
                  "pickups": 20,
                  "returns": 5,
                  "relocations": 3
                }
                """.formatted(bento.getId(), interactionDate);

        mockMvc.perform(post("/api/interactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bentoId").value(bento.getId()))
                .andExpect(jsonPath("$.bentoName").value("Chicken Bento"))
                .andExpect(jsonPath("$.pickups").value(20))
                .andExpect(jsonPath("$.returns").value(5))
                .andExpect(jsonPath("$.relocations").value(3));

        mockMvc.perform(get("/api/interactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].date").value(interactionDate.toString()));
    }

    @Test
    void negativeQuantitiesAreRejected() throws Exception {
        String body = """
                {
                  "bentoId": %d,
                  "date": "%s",
                  "pickups": -1,
                  "returns": -1,
                  "relocations": -1
                }
                """.formatted(bento.getId(), interactionDate);

        mockMvc.perform(post("/api/interactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.pickups").exists())
                .andExpect(jsonPath("$.fieldErrors.returns").exists())
                .andExpect(jsonPath("$.fieldErrors.relocations").exists());
    }

    @Test
    void unknownBentoReturns404() throws Exception {
        String body = """
                {
                  "bentoId": 9999,
                  "date": "%s",
                  "pickups": 1,
                  "returns": 0,
                  "relocations": 0
                }
                """.formatted(interactionDate);

        mockMvc.perform(post("/api/interactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("Bento not found")));
    }
}