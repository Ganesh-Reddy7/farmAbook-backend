package com.farmabook.farmAbook.loan.controller;

import com.farmabook.farmAbook.common.config.SecurityConfig;
import com.farmabook.farmAbook.common.security.JwtAuthenticationFilter;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.loan.entity.InterestCalculationHistory;
import com.farmabook.farmAbook.loan.entity.LoanTransaction;
import com.farmabook.farmAbook.loan.repository.InterestCalculationHistoryRepository;
import com.farmabook.farmAbook.loan.repository.LoanPaymentRepository;
import com.farmabook.farmAbook.loan.repository.LoanRepository;
import com.farmabook.farmAbook.loan.service.InterestCalculatorService;
import com.farmabook.farmAbook.loan.service.LoanCalculator;
import com.farmabook.farmAbook.loan.service.LoanService;
import com.farmabook.farmAbook.loan.service.SummaryService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Farmer 1 owns loan 10 and history 20. Farmer 2 must not reach any of it. */
@WebMvcTest({LoanController.class, SummaryController.class, InterestCalculatorController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class, FarmerAccessService.class,
        LoanService.class, LoanCalculator.class, SummaryService.class, InterestCalculatorService.class})
class LoanOwnershipTest {

    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;
    @MockitoBean private FarmerRepository farmerRepository;
    @MockitoBean private LoanRepository loanRepository;
    @MockitoBean private LoanPaymentRepository loanPaymentRepository;
    @MockitoBean private InterestCalculationHistoryRepository historyRepository;

    @BeforeEach
    void setUp() {
        Farmer owner = farmer(1L);
        Farmer other = farmer(2L);
        when(farmerRepository.findByUser_UserId(OWNER)).thenReturn(Optional.of(owner));
        when(farmerRepository.findByUser_UserId(OTHER)).thenReturn(Optional.of(other));

        LoanTransaction loan = new LoanTransaction();
        loan.setId(10L);
        loan.setFarmer(owner);
        loan.setPrincipal(1000.0);
        loan.setUpdatedPrincipal(1000.0);
        loan.setRemainingPrincipal(1000.0);
        loan.setInterestRate(2.0);
        loan.setStartDate(LocalDate.now());
        loan.setLastCompoundedDate(LocalDate.now());
        when(loanRepository.findById(10L)).thenReturn(Optional.of(loan));
        when(loanRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        InterestCalculationHistory history = new InterestCalculationHistory();
        history.setId(20L);
        history.setFarmerId(1L);
        when(historyRepository.findById(20L)).thenReturn(Optional.of(history));
        when(historyRepository.existsByFarmerId(1L)).thenReturn(true);
        when(historyRepository.existsByFarmerIdAndCalculationType(1L, "SIMPLE")).thenReturn(true);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            POST   | /api/loans                                       | loan
            POST   | /api/loans/payment                               | payment
            GET    | /api/loans/current-interest/10                   |
            GET    | /api/loans/farmer/1                              |
            GET    | /api/loans/farmer/1/type?isGiven=true            |
            GET    | /api/loans/10/payments                           |
            GET    | /api/loans/10/raw-payments                       |
            PUT    | /api/loans/10/close                              |
            GET    | /api/summary/1                                   |
            POST   | /api/interest/simple                             | interest
            POST   | /api/interest/compound                           | interest
            GET    | /api/interest/histroy/1                          |
            GET    | /api/interest/farmer/1/type/simple               |
            DELETE | /api/interest/deleteHistory/20                   |
            DELETE | /api/interest/deleteHistory/farmer/1             |
            DELETE | /api/interest/deleteHistory/farmer/1/type/simple |
            """)
    void ownerIsAllowedAndOtherFarmerIsForbidden(String method, String url, String body) throws Exception {
        call(OTHER, method, url, body).andExpect(status().isForbidden());
        verify(loanRepository, never()).save(any());
        verify(loanPaymentRepository, never()).saveAll(any());
        verify(historyRepository, never()).save(any());
        verify(historyRepository, never()).deleteById(anyLong());
        verify(historyRepository, never()).deleteByFarmerId(anyLong());
        verify(historyRepository, never()).deleteByFarmerIdAndCalculationType(anyLong(), anyString());

        call(OWNER, method, url, body).andExpect(status().isOk());
    }

    @Test
    void interestCalculationWithoutFarmerIdStillWorks() throws Exception {
        call(OTHER, "POST", "/api/interest/simple", "interestNoFarmer").andExpect(status().isOk());
    }

    private ResultActions call(UUID userId, String method, String url, String body) throws Exception {
        String token = jwtUtil.generateToken(userId.toString(), Set.of("FARMER"), 5);
        var req = request(HttpMethod.valueOf(method), url).header("Authorization", "Bearer " + token);
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        return mockMvc.perform(req);
    }

    private String json(String body) {
        String interest = "\"principal\":1000,\"rate\":2,\"startDate\":\"2026-01-01\",\"endDate\":\"2026-06-01\"";
        return switch (body) {
            case "loan" -> "{\"farmerId\":1,\"principal\":1000,\"interestRate\":2,\"isGiven\":true}";
            case "payment" -> "{\"id\":10,\"amount\":100}";
            case "interest" -> "{\"farmerId\":1," + interest + "}";
            case "interestNoFarmer" -> "{" + interest + "}";
            default -> throw new IllegalArgumentException(body);
        };
    }

    private Farmer farmer(Long id) {
        Farmer farmer = new Farmer();
        farmer.setId(id);
        return farmer;
    }
}
