package com.practice.demo;

import com.practice.demo.entity.Bento;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BentoApiIntegrationTest extends ApiIntegrationTestSupport {

    @Test
    void crudLifecycleWorks() throws Exception {
        String createBody = """
                {
                  "name": "Chicken Bento",
                  "description": "Grilled chicken",
                  "price": 8.5,
                  "category": "Main",
                  "active": true
                }
                """;

        mockMvc.perform(post("/api/bentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Chicken Bento"))
                .andExpect(jsonPath("$.active").value(true));

        Long id = bentoRepository.findAll().get(0).getId();

        mockMvc.perform(get("/api/bentos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/bentos/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Chicken Bento"));

        String updateBody = """
                {
                  "name": "Updated Chicken Bento",
                  "description": "Updated description",
                  "price": 9.0,
                  "category": "Premium",
                  "active": false
                }
                """;

        mockMvc.perform(put("/api/bentos/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Chicken Bento"))
                .andExpect(jsonPath("$.category").value("Premium"))
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(delete("/api/bentos/{id}", id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/bentos/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("Bento not found")));
    }

    @Test
    void createRejectsMissingName() throws Exception {
        String body = """
                {
                  "price": 8.5,
                  "category": "Main"
                }
                """;

        mockMvc.perform(post("/api/bentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.name").exists());
    }

    @Test
    void createRejectsNegativePrice() throws Exception {
        String body = """
                {
                  "name": "Bad Bento",
                  "price": -1,
                  "category": "Main"
                }
                """;

        mockMvc.perform(post("/api/bentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.price").exists());
    }

    @Test
    void getUnknownBentoReturns404() throws Exception {
        mockMvc.perform(get("/api/bentos/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void deletingBentoAlsoDeletesHistory() throws Exception {
        Bento bento = bentoRepository.save(new Bento("Temp", "Temp", 5.0, "Main", true));

        mockMvc.perform(delete("/api/bentos/{id}", bento.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/bentos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}