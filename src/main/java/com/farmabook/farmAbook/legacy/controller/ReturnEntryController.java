package com.farmabook.farmAbook.legacy.controller;

import com.farmabook.farmAbook.cultivation.dto.YearlyInvestmentSummaryDTO;
import com.farmabook.farmAbook.legacy.dto.ReturnEntryDTO;
import com.farmabook.farmAbook.legacy.service.ReturnEntryService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/returns")
public class ReturnEntryController {

    private final ReturnEntryService returnEntryService;

    public ReturnEntryController(ReturnEntryService returnEntryService) {
        this.returnEntryService = returnEntryService;
    }

    @PostMapping
    public ResponseEntity<ReturnEntryDTO> createReturn(@AuthenticationPrincipal UUID userId, @Valid @RequestBody ReturnEntryDTO dto) {
        ReturnEntryDTO created = returnEntryService.createReturn(userId, dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/farmer/{farmerId}/crop/{cropId}/returns")
    public List<ReturnEntryDTO> getReturnsByCropAndFarmerForYear(
            @AuthenticationPrincipal UUID userId, @PathVariable Long farmerId,
            @PathVariable Long cropId,
            @RequestParam int year) {

        return returnEntryService.getReturnsByCropAndFarmerForFinancialYear(userId, cropId, farmerId, year);
    }


    @GetMapping
    public ResponseEntity<List<ReturnEntryDTO>> getAllReturns(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(returnEntryService.getAllReturns(userId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReturnEntryDTO> getReturnById(@AuthenticationPrincipal UUID userId, @PathVariable Long id) {
        return ResponseEntity.ok(returnEntryService.getReturnById(userId, id));
    }

    @GetMapping("/investment/{investmentId}")
    public ResponseEntity<List<ReturnEntryDTO>> getReturnsByInvestment(@AuthenticationPrincipal UUID userId, @PathVariable Long investmentId) {
        return ResponseEntity.ok(returnEntryService.getReturnsByInvestment(userId, investmentId));
    }

    @GetMapping("/farmer/{farmerId}")
    public ResponseEntity<List<ReturnEntryDTO>> getReturnsByFarmer(@AuthenticationPrincipal UUID userId, @PathVariable Long farmerId) {
        return ResponseEntity.ok(returnEntryService.getReturnsByFarmerId(userId, farmerId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteReturn(@AuthenticationPrincipal UUID userId, @PathVariable Long id) {
        returnEntryService.deleteReturn(userId, id);
        return ResponseEntity.noContent().build();
    }

    // Create return for a farmer (investment auto-detected)
    @PostMapping("/farmer/{farmerId}")
    public ResponseEntity<ReturnEntryDTO> createReturnForFarmer(
            @AuthenticationPrincipal UUID userId, @PathVariable Long farmerId,
            @Valid @RequestBody ReturnEntryDTO returnEntryDTO) {
        ReturnEntryDTO created = returnEntryService.createReturnForFarmer(userId, farmerId, returnEntryDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/farmer/{farmerId}/returns/yearly")
    public List<YearlyInvestmentSummaryDTO> getYearlyReturns(
            @AuthenticationPrincipal UUID userId, @PathVariable Long farmerId,
            @RequestParam(defaultValue = "5") int lastYears) {

        return returnEntryService.getYearlyReturns(userId, farmerId, lastYears);
    }
}
