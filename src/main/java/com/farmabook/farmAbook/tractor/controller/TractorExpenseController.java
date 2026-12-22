package com.farmabook.farmAbook.tractor.controller;

import com.farmabook.farmAbook.tractor.dto.ExpenseTrendRangeDTO;
import com.farmabook.farmAbook.tractor.dto.TractorExpenseDTO;
import com.farmabook.farmAbook.tractor.dto.TractorExpenseSummaryDTO;
import com.farmabook.farmAbook.tractor.dto.YearlyExpenseDTO;
import com.farmabook.farmAbook.tractor.service.TractorExpenseService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tractor-expenses")
public class TractorExpenseController {

    private final TractorExpenseService expenseService;

    public TractorExpenseController(TractorExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    // ✅ Create new expense
    @PostMapping
    public ResponseEntity<TractorExpenseDTO> addExpense(@AuthenticationPrincipal UUID userId, @RequestBody TractorExpenseDTO expense) {
        TractorExpenseDTO saved = expenseService.saveExpense(userId, expense);
        return ResponseEntity.ok(saved);
    }

    // ✅ Get all expenses for a farmer
    @GetMapping("/farmer/{farmerId}")
    public ResponseEntity<List<TractorExpenseDTO>> getExpensesByFarmer(@AuthenticationPrincipal UUID userId, @PathVariable Long farmerId) {
        List<TractorExpenseDTO> expenses = expenseService.getExpensesByFarmer(userId, farmerId);
        return ResponseEntity.ok(expenses);
    }

    // ✅ Get all expenses for a tractor
    @GetMapping("/tractor/{tractorId}")
    public ResponseEntity<List<TractorExpenseDTO>> getExpensesByTractor(@AuthenticationPrincipal UUID userId, @PathVariable Long tractorId) {
        List<TractorExpenseDTO> expenses = expenseService.getExpensesByTractor(userId, tractorId);
        return ResponseEntity.ok(expenses);
    }

    @GetMapping("/expense-trend-range")
    public ResponseEntity<ExpenseTrendRangeDTO> getExpenseTrendRange(
            @AuthenticationPrincipal UUID userId,
            @RequestParam Long farmerId,
            @RequestParam int startYear,
            @RequestParam int endYear
    ) {
        return ResponseEntity.ok(
                expenseService.getExpenseTrendRange(userId, farmerId, startYear, endYear)
        );
    }

    @GetMapping("/farmer/{farmerId}/summary")
    public ResponseEntity<TractorExpenseSummaryDTO> getSummary(@AuthenticationPrincipal UUID userId, @PathVariable Long farmerId) {
        return ResponseEntity.ok(expenseService.getFarmerExpenseSummary(userId, farmerId));
    }

    @GetMapping("/farmer/year-month-wise/{farmerId}")
    public ResponseEntity<List<TractorExpenseDTO>> getExpenses(
            @AuthenticationPrincipal UUID userId,
            @PathVariable Long farmerId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month
    ) {
        return ResponseEntity.ok(expenseService.getExpensesByFilter(userId, farmerId, year, month));
    }


}
