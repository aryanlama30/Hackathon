package com.practice.demo.service;

import com.practice.demo.dto.DailySalesRequest;
import com.practice.demo.dto.DailySalesResponse;
import com.practice.demo.dto.SalesSummaryResponse;
import com.practice.demo.entity.Bento;
import com.practice.demo.entity.DailySales;
import com.practice.demo.exception.ResourceNotFoundException;
import com.practice.demo.repository.BentoRepository;
import com.practice.demo.repository.DailySalesRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class DailySalesService {

    private final DailySalesRepository dailySalesRepository;
    private final BentoRepository bentoRepository;

    public DailySalesService(DailySalesRepository dailySalesRepository, BentoRepository bentoRepository) {
        this.dailySalesRepository = dailySalesRepository;
        this.bentoRepository = bentoRepository;
    }

    @Transactional(readOnly = true)
    public List<DailySalesResponse> findAll(LocalDate date) {
        List<DailySales> records = (date == null)
                ? dailySalesRepository.findAll(Sort.by(Sort.Direction.ASC, "date").and(Sort.by(Sort.Direction.ASC, "id")))
                : dailySalesRepository.findByDate(date);
        return records.stream().map(this::toResponse).toList();
    }

    @Transactional
    public DailySalesResponse create(DailySalesRequest request) {
        Bento bento = bentoRepository.findById(request.getBentoId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Bento not found with id " + request.getBentoId()));

        int produced = request.getQuantityProduced();
        int sold = request.getQuantitySold();
        int wasted = request.getQuantityWasted();

        if (produced < 0 || sold < 0 || wasted < 0) {
            throw new IllegalArgumentException("Quantities cannot be negative");
        }
        if (sold + wasted > produced) {
            throw new IllegalArgumentException(
                    "quantitySold + quantityWasted cannot exceed quantityProduced");
        }

        double discount = request.getDiscountApplied() == null ? 0.0 : request.getDiscountApplied();
        DailySales sales = new DailySales(bento, request.getDate(), produced, sold, wasted, discount);
        return toResponse(dailySalesRepository.save(sales));
    }

    @Transactional(readOnly = true)
    public SalesSummaryResponse summary() {
        List<DailySales> all = dailySalesRepository.findAll();

        long totalProduced = 0;
        long totalSold = 0;
        long totalWasted = 0;
        double totalRevenue = 0.0;

        for (DailySales sales : all) {
            totalProduced += sales.getQuantityProduced();
            totalSold += sales.getQuantitySold();
            totalWasted += sales.getQuantityWasted();
            double unitPrice = sales.getBento().getPrice();
            double discountFactor = 1.0 - (sales.getDiscountApplied() / 100.0);
            totalRevenue += sales.getQuantitySold() * unitPrice * discountFactor;
        }

        double wastePercentage = totalProduced == 0
                ? 0.0
                : round2(totalWasted * 100.0 / totalProduced);

        return new SalesSummaryResponse(
                totalProduced,
                totalSold,
                totalWasted,
                wastePercentage,
                all.size(),
                round2(totalRevenue));
    }

    private DailySalesResponse toResponse(DailySales sales) {
        return new DailySalesResponse(
                sales.getId(),
                sales.getBento().getId(),
                sales.getBento().getName(),
                sales.getDate(),
                sales.getQuantityProduced(),
                sales.getQuantitySold(),
                sales.getQuantityWasted(),
                sales.getDiscountApplied());
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}