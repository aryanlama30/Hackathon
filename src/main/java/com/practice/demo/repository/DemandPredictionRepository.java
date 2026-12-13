package com.practice.demo.repository;

import com.practice.demo.entity.DemandPrediction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DemandPredictionRepository extends JpaRepository<DemandPrediction, Long> {

    List<DemandPrediction> findByPredictionDate(LocalDate predictionDate);

    List<DemandPrediction> findAllByOrderByPredictionDateDescIdAsc();

    Optional<DemandPrediction> findFirstByOrderByPredictionDateDescIdDesc();

    void deleteByPredictionDate(LocalDate predictionDate);

    void deleteByBentoId(Long bentoId);
}