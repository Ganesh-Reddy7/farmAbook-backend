package com.farmabook.farmAbook.tractor.controller;

import com.farmabook.farmAbook.tractor.dto.MonthlyStatsResponse;
import com.farmabook.farmAbook.tractor.dto.TractorDTO;
import com.farmabook.farmAbook.tractor.dto.TractorResponseDTO;
import com.farmabook.farmAbook.tractor.dto.TractorSummaryDTO;
import com.farmabook.farmAbook.tractor.dto.YearlyStatsResponse;
import com.farmabook.farmAbook.tractor.service.TractorService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tractor")
public class TractorController {

    private final TractorService tractorService;

    public TractorController(TractorService tractorService) {
        this.tractorService = tractorService;
    }

    // Add a tractor
    @PostMapping("/addTractor")
    public ResponseEntity<TractorResponseDTO> addTractor(@AuthenticationPrincipal UUID userId, @RequestBody TractorDTO tractorDTO) {
        TractorResponseDTO saved = tractorService.saveTractor(userId, tractorDTO);
        return ResponseEntity.ok(saved);
    }

    @GetMapping("/farmer/{farmerId}/getTractorDetails")
    public ResponseEntity<List<TractorSummaryDTO>> getTractorSummary(@AuthenticationPrincipal UUID userId, @PathVariable Long farmerId) {
        List<TractorSummaryDTO> summaries = tractorService.getTractorSummariesByFarmer(userId, farmerId);
        return ResponseEntity.ok(summaries);
    }

    // Get all tractors by farmer
    @GetMapping("/farmer/{farmerId}")
    public ResponseEntity<List<TractorResponseDTO>> getTractorsByFarmer(@AuthenticationPrincipal UUID userId, @PathVariable Long farmerId) {
        List<TractorResponseDTO> tractors = tractorService.getAllTractorsByFarmer(userId, farmerId);
        return ResponseEntity.ok(tractors);
    }

    // Get tractor by ID
    @GetMapping("/{id}")
    public ResponseEntity<TractorResponseDTO> getTractor(@AuthenticationPrincipal UUID userId, @PathVariable Long id) {
        return tractorService.getTractorById(userId, id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/yearly-stats")
    public ResponseEntity<YearlyStatsResponse> getYearlyStats(
            @AuthenticationPrincipal UUID userId,
            @RequestParam Long farmerId,
            @RequestParam int startYear,
            @RequestParam int endYear
    ) {
        return ResponseEntity.ok(tractorService.getYearlyStats(userId, farmerId, startYear, endYear));
    }

    @GetMapping("/monthly")
    public ResponseEntity<MonthlyStatsResponse> getMonthlyStats(
            @AuthenticationPrincipal UUID userId,
            @RequestParam Long farmerId,
            @RequestParam Integer year,
            @RequestParam(required = false) Long tractorId
    ) {
        return ResponseEntity.ok(tractorService.getMonthlyStats(userId, farmerId, year, tractorId));
    }

    // Delete tractor
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTractor(@AuthenticationPrincipal UUID userId, @PathVariable Long id) {
        tractorService.deleteTractor(userId, id);
        return ResponseEntity.noContent().build();
    }
}
