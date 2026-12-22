package com.farmabook.farmAbook.loan.controller;

import com.farmabook.farmAbook.loan.dto.LoanPaymentDTO;
import com.farmabook.farmAbook.loan.dto.LoanTransactionDTO;
import com.farmabook.farmAbook.loan.entity.LoanPayment;
import com.farmabook.farmAbook.loan.service.LoanService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.io.IOException;
import org.springframework.web.multipart.MultipartFile;


import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/loans")
public class LoanController {

    private final LoanService loanService;

    public LoanController(LoanService loanService) {
        this.loanService = loanService;
    }

    @PostMapping
    public ResponseEntity<LoanTransactionDTO> createLoan(@AuthenticationPrincipal UUID userId, @RequestBody LoanTransactionDTO dto , @RequestParam(value = "bondImage", required = false) MultipartFile bondImage) throws IOException{
        LoanTransactionDTO created = loanService.createLoan(userId, dto, bondImage);
        return ResponseEntity.ok(created);
    }

    @PostMapping("/payment")
    public ResponseEntity<LoanTransactionDTO> makePayment(@AuthenticationPrincipal UUID userId, @RequestBody LoanPaymentDTO dto) {
        return ResponseEntity.ok(loanService.makePayment(userId, dto));
    }

    @GetMapping("/current-interest/{loanId}")
    public ResponseEntity<Double> getCurrentInterest(@AuthenticationPrincipal UUID userId, @PathVariable Long loanId) {
        return ResponseEntity.ok(loanService.calculateCurrentInterest(userId, loanId));
    }

    @GetMapping("/farmer/{farmerId}")
    public ResponseEntity<List<LoanTransactionDTO>> getLoansByFarmer(@AuthenticationPrincipal UUID userId, @PathVariable Long farmerId) {
        return ResponseEntity.ok(loanService.getLoansByFarmer(userId, farmerId));
    }

    @GetMapping("/{loanId}/payments")
    public ResponseEntity<List<LoanPayment>> getPaymentsByLoan(@AuthenticationPrincipal UUID userId, @PathVariable Long loanId) {
        List<LoanPayment> payments = loanService.getPaymentEntitiesByLoanId(userId, loanId);
        return ResponseEntity.ok(payments);
    }

    //  GET /api/loans/farmer/{farmerId}/type?isGiven=true
    @GetMapping("/farmer/{farmerId}/type")
    public ResponseEntity<List<LoanTransactionDTO>> getLoansByFarmerAndType(
            @AuthenticationPrincipal UUID userId,
            @PathVariable Long farmerId,
            @RequestParam Boolean isGiven) {
        return ResponseEntity.ok(loanService.getLoansByFarmerAndType(userId, farmerId, isGiven));
    }

    @PutMapping("/{id}/close")
    public ResponseEntity<LoanTransactionDTO> closeLoan(@AuthenticationPrincipal UUID userId, @PathVariable Long id) {
        LoanTransactionDTO closedLoan = loanService.closeLoan(userId, id);
        return ResponseEntity.ok(closedLoan);
    }

    @GetMapping("/{loanId}/raw-payments")
    public ResponseEntity<List<LoanPaymentDTO>> getLoanPayments(@AuthenticationPrincipal UUID userId, @PathVariable Long loanId) {
        List<LoanPaymentDTO> payments = loanService.getPaymentsByLoanId(userId, loanId);
        return ResponseEntity.ok(payments);
    }

}
