package com.practice.demo.repository;

import com.practice.demo.entity.DailySales;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface DailySalesRepository extends JpaRepository<DailySales, Long> {

    List<DailySales> findByDate(LocalDate date);

    List<DailySales> findByBentoId(Long bentoId);

    List<DailySales> findByBentoIdAndDateBetweenOrderByDateAsc(Long bentoId, LocalDate from, LocalDate to);

    List<DailySales> findByDateBetweenOrderByDateAsc(LocalDate from, LocalDate to);

    void deleteByBentoId(Long bentoId);
}