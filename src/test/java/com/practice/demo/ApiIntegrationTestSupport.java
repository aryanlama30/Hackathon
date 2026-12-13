package com.practice.demo;

import com.practice.demo.repository.BentoRepository;
import com.practice.demo.repository.CustomerInteractionRepository;
import com.practice.demo.repository.DailySalesRepository;
import com.practice.demo.repository.DemandPredictionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
abstract class ApiIntegrationTestSupport {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected BentoRepository bentoRepository;

    @Autowired
    protected DailySalesRepository dailySalesRepository;

    @Autowired
    protected CustomerInteractionRepository customerInteractionRepository;

    @Autowired
    protected DemandPredictionRepository demandPredictionRepository;

    @BeforeEach
    void cleanDatabase() {
        demandPredictionRepository.deleteAll();
        customerInteractionRepository.deleteAll();
        dailySalesRepository.deleteAll();
        bentoRepository.deleteAll();
    }
}