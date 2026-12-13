package com.practice.demo.repository;

import com.practice.demo.entity.Bento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BentoRepository extends JpaRepository<Bento, Long> {

    List<Bento> findByActiveTrue();

    Optional<Bento> findByNameIgnoreCase(String name);
}