package com.practice.demo.service;

import com.practice.demo.dto.BentoRequest;
import com.practice.demo.dto.BentoResponse;
import com.practice.demo.entity.Bento;
import com.practice.demo.exception.ResourceNotFoundException;
import com.practice.demo.repository.BentoRepository;
import com.practice.demo.repository.CustomerInteractionRepository;
import com.practice.demo.repository.DailySalesRepository;
import com.practice.demo.repository.DemandPredictionRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BentoService {

    private final BentoRepository bentoRepository;
    private final DailySalesRepository dailySalesRepository;
    private final CustomerInteractionRepository customerInteractionRepository;
    private final DemandPredictionRepository demandPredictionRepository;

    public BentoService(BentoRepository bentoRepository,
                        DailySalesRepository dailySalesRepository,
                        CustomerInteractionRepository customerInteractionRepository,
                        DemandPredictionRepository demandPredictionRepository) {
        this.bentoRepository = bentoRepository;
        this.dailySalesRepository = dailySalesRepository;
        this.customerInteractionRepository = customerInteractionRepository;
        this.demandPredictionRepository = demandPredictionRepository;
    }

    @Transactional(readOnly = true)
    public List<BentoResponse> findAll() {
        return bentoRepository.findAll(Sort.by(Sort.Direction.ASC, "id"))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public BentoResponse findById(Long id) {
        return toResponse(getEntity(id));
    }

    @Transactional
    public BentoResponse create(BentoRequest request) {
        Bento bento = new Bento(
                request.getName().trim(),
                trimToNull(request.getDescription()),
                request.getPrice(),
                request.getCategory().trim(),
                request.getActive() == null || request.getActive());
        return toResponse(bentoRepository.save(bento));
    }

    @Transactional
    public BentoResponse update(Long id, BentoRequest request) {
        Bento bento = getEntity(id);
        bento.setName(request.getName().trim());
        bento.setDescription(trimToNull(request.getDescription()));
        bento.setPrice(request.getPrice());
        bento.setCategory(request.getCategory().trim());
        if (request.getActive() != null) {
            bento.setActive(request.getActive());
        }
        return toResponse(bentoRepository.save(bento));
    }

    @Transactional
    public void delete(Long id) {
        Bento bento = getEntity(id);
        demandPredictionRepository.deleteByBentoId(id);
        customerInteractionRepository.deleteByBentoId(id);
        dailySalesRepository.deleteByBentoId(id);
        bentoRepository.delete(bento);
    }

    @Transactional(readOnly = true)
    public Bento getEntity(Long id) {
        return bentoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bento not found with id " + id));
    }

    private BentoResponse toResponse(Bento bento) {
        return new BentoResponse(
                bento.getId(),
                bento.getName(),
                bento.getDescription(),
                bento.getPrice(),
                bento.getCategory(),
                bento.isActive());
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}