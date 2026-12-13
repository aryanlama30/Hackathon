package com.practice.demo.repository;

import com.practice.demo.entity.CustomerInteraction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface CustomerInteractionRepository extends JpaRepository<CustomerInteraction, Long> {

    List<CustomerInteraction> findByDate(LocalDate date);

    List<CustomerInteraction> findByBentoId(Long bentoId);

    List<CustomerInteraction> findByBentoIdAndDateBetweenOrderByDateAsc(Long bentoId, LocalDate from, LocalDate to);

    boolean existsByBentoIdAndDate(Long bentoId, LocalDate date);

    void deleteByBentoId(Long bentoId);
}