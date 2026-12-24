package com.farmabook.farmAbook.cultivation.controller;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.entity.VernacularName;
import com.farmabook.farmAbook.catalog.crop.repository.CropMetaDataRepository;
import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.catalog.location.entity.State;
import com.farmabook.farmAbook.common.config.SecurityConfig;
import com.farmabook.farmAbook.common.security.JwtAuthenticationFilter;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.cultivation.entity.CropReturn;
import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.cultivation.repository.CropReturnRepository;
import com.farmabook.farmAbook.cultivation.repository.InvestmentRepository;
import com.farmabook.farmAbook.cultivation.repository.ParcelCropCycleRepository;
import com.farmabook.farmAbook.cultivation.service.CropCycleTotalsService;
import com.farmabook.farmAbook.cultivation.service.CropReturnService;
import com.farmabook.farmAbook.cultivation.service.CultivationReportService;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.land.entity.Parcel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** OWNER has one crop cycle with one return. OTHER must not reach either. */
@WebMvcTest({CropReturnController.class, CultivationReportController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class, FarmerAccessService.class,
        CropReturnService.class, CropCycleTotalsService.class, CultivationReportService.class,
        CropNameService.class})
class CropReturnApiTest {

    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();
    private static final UUID CYCLE = UUID.randomUUID();
    private static final UUID RETURN = UUID.randomUUID();

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;
    @MockitoBean private FarmerRepository farmerRepository;
    @MockitoBean private ParcelCropCycleRepository cycleRepository;
    @MockitoBean private CropReturnRepository returnRepository;
    @MockitoBean private InvestmentRepository investmentRepository;
    @MockitoBean private CropMetaDataRepository cropMetaDataRepository;

    private ParcelCropCycle cycle;
    private CropReturn entry;
    private Farmer owner;

    @BeforeEach
    void setUp() {
        owner = farmer();
        Farmer other = farmer();
        when(farmerRepository.findByUser_UserId(OWNER)).thenReturn(Optional.of(owner));
        when(farmerRepository.findByUser_UserId(OTHER)).thenReturn(Optional.of(other));

        Parcel parcel = new Parcel();
        parcel.setFarmer(owner);
        cycle = new ParcelCropCycle();
        cycle.setCycleId(CYCLE);
        cycle.setParcel(parcel);
        cycle.setCrop(crop("Rice"));
        when(cycleRepository.findByCycleId(CYCLE)).thenReturn(Optional.of(cycle));

        entry = new CropReturn();
        entry.setReturnId(RETURN);
        entry.setCropCycle(cycle);
        when(returnRepository.findByReturnId(RETURN)).thenReturn(Optional.of(entry));
        when(returnRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        CropReturnRepository.Totals totals = mock(CropReturnRepository.Totals.class);
        when(totals.getAmount()).thenReturn(new BigDecimal("500"));
        when(totals.getQuantity()).thenReturn(new BigDecimal("20"));
        when(returnRepository.sumByCycle(CYCLE)).thenReturn(totals);
        when(investmentRepository.sumByCropCycle_CycleId(CYCLE)).thenReturn(new BigDecimal("300"));
        when(investmentRepository.sumRemainingByCycle(CYCLE)).thenReturn(new BigDecimal("100"));
    }

    @Test
    void creatingAReturnUpdatesTheCycleTotals() throws Exception {
        call(OWNER, "POST", "/api/crop-returns", body("500", "2026-05-01"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.response.amount").value(500))
                .andExpect(jsonPath("$.response.quantity").value(0))
                .andExpect(jsonPath("$.response.date").value("2026-05-01"))
                .andExpect(jsonPath("$.response.cropName").value("Rice"));

        assertThat(cycle.getTotalReturns()).isEqualByComparingTo("500");
        assertThat(cycle.getTotalProduction()).isEqualByComparingTo("20");
        assertThat(cycle.getTotalInvestment()).isEqualByComparingTo("300");
        assertThat(cycle.getRemainingInvestment()).isEqualByComparingTo("100");
    }

    @Test
    void theLocalCropNameFollowsTheLanguageOfTheRequest() throws Exception {
        State telangana = new State();
        telangana.setStateCode("36");
        cycle.getParcel().setState(telangana);
        cycle.getCrop().setVernacularNames(Map.of("tg", local("వరి"), "hi", local("चावल")));
        when(returnRepository.findForFarmer(any(), any(), any())).thenReturn(List.of(entry));

        for (String[] expected : new String[][]{{null, "వరి"}, {"en", "వరి"}, {"te", "వరి"}, {"hi", "चावल"}}) {
            var list = get("/api/crop-returns/financial-year/2026")
                    .header("Authorization", "Bearer " + jwtUtil.generateToken(OWNER.toString(), Set.of("FARMER"), 5));
            if (expected[0] != null) list.header("Accept-Language", expected[0]);
            mockMvc.perform(list)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.response[0].cropName").value("Rice"))
                    .andExpect(jsonPath("$.response[0].cropDisplayName").value(expected[1]));
        }
    }

    private VernacularName local(String name) {
        VernacularName entry = new VernacularName();
        entry.setNameLocal(name);
        return entry;
    }

    @Test
    void deletingAReturnIsSoftAndUpdatesTheCycleTotals() throws Exception {
        call(OWNER, "DELETE", "/api/crop-returns/" + RETURN, null).andExpect(status().isOk());
        assertThat(entry.getIsActive()).isFalse();
        verify(cycleRepository).save(cycle);
    }

    @Test
    void otherFarmersAreForbidden() throws Exception {
        call(OTHER, "POST", "/api/crop-returns", body("500", "2026-05-01")).andExpect(status().isForbidden());
        call(OTHER, "GET", "/api/crop-returns/crop-cycle/" + CYCLE, null).andExpect(status().isForbidden());
        call(OTHER, "DELETE", "/api/crop-returns/" + RETURN, null).andExpect(status().isForbidden());
        verify(returnRepository, never()).save(any());
        verify(cycleRepository, never()).save(any());
    }

    @Test
    void listsAndReportsOnlyQueryTheLoggedInFarmer() throws Exception {
        LocalDate start = LocalDate.of(2026, 4, 1);
        LocalDate end = LocalDate.of(2027, 3, 31);
        call(OWNER, "GET", "/api/crop-returns/financial-year/2026", null).andExpect(status().isOk());
        call(OWNER, "GET", "/api/cultivation-reports/overview?startYear=2026&endYear=2026", null).andExpect(status().isOk());
        call(OWNER, "GET", "/api/cultivation-reports/crops?year=2026", null).andExpect(status().isOk());
        verify(returnRepository).findForFarmer(owner.getFarmerId(), start, end);
        verify(returnRepository).sumByDate(owner.getFarmerId(), start, end);
        verify(returnRepository).sumByCrop(owner.getFarmerId(), start, end);
        verify(investmentRepository).sumByDate(owner.getFarmerId(), start, end);
        verify(investmentRepository).sumByCrop(owner.getFarmerId(), start, end);
    }

    @Test
    void loginIsRequired() throws Exception {
        mockMvc.perform(get("/api/cultivation-reports/crops")).andExpect(status().is4xxClientError());
        mockMvc.perform(get("/api/crop-returns/financial-year/2026")).andExpect(status().is4xxClientError());
    }

    @Test
    void missingOrDeletedCyclesAreNotFound() throws Exception {
        call(OWNER, "GET", "/api/crop-returns/crop-cycle/" + UUID.randomUUID(), null).andExpect(status().isNotFound());
        cycle.setIsActive(false);
        call(OWNER, "POST", "/api/crop-returns", body("500", "2026-05-01")).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "1.234", "99999999999", "null"})
    void badAmountsAreRejected(String amount) throws Exception {
        call(OWNER, "POST", "/api/crop-returns", body(amount, "2026-05-01")).andExpect(status().isBadRequest());
        verify(returnRepository, never()).save(any());
    }

    @Test
    void overviewSplitsYearsInAprilAndCalculatesProfit() throws Exception {
        var march = investment(LocalDate.of(2026, 3, 31), "100", "40");
        var april = investment(LocalDate.of(2026, 4, 1), "300", "0");
        var harvest = harvest(LocalDate.of(2026, 10, 1), "400", "25");
        when(investmentRepository.sumByDate(any(), any(), any())).thenReturn(List.of(march, april));
        when(returnRepository.sumByDate(any(), any(), any())).thenReturn(List.of(harvest));

        call(OWNER, "GET", "/api/cultivation-reports/overview?startYear=2024&endYear=2026", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response.length()").value(3))
                .andExpect(jsonPath("$.response[0].totalInvestment").value(0))
                .andExpect(jsonPath("$.response[0].profitPercentage").value(0))
                .andExpect(jsonPath("$.response[1].year").value(2025))
                .andExpect(jsonPath("$.response[1].totalInvestment").value(100))
                .andExpect(jsonPath("$.response[1].totalRemaining").value(40))
                .andExpect(jsonPath("$.response[1].profitOrLoss").value(-100))
                .andExpect(jsonPath("$.response[2].totalReturns").value(400))
                .andExpect(jsonPath("$.response[2].totalProduction").value(25))
                .andExpect(jsonPath("$.response[2].profitOrLoss").value(100))
                .andExpect(jsonPath("$.response[2].profitPercentage").value(33.33));
    }

    @Test
    void cropReportRanksByProfitAndKeepsCropsWithOnlyInvestmentsOrReturns() throws Exception {
        CropMetaData rice = crop("Rice");
        CropMetaData cotton = crop("Cotton");
        var invested = mock(InvestmentRepository.CropTotals.class);
        when(invested.getCropId()).thenReturn(cotton.getId());
        when(invested.getAmount()).thenReturn(new BigDecimal("200"));
        var returned = mock(CropReturnRepository.CropTotals.class);
        when(returned.getCropId()).thenReturn(rice.getId());
        when(returned.getAmount()).thenReturn(new BigDecimal("900"));
        when(returned.getQuantity()).thenReturn(new BigDecimal("30"));
        when(investmentRepository.sumByCrop(any(), any(), any())).thenReturn(List.of(invested));
        when(returnRepository.sumByCrop(any(), any(), any())).thenReturn(List.of(returned));
        when(cropMetaDataRepository.findAllById(eq(Set.of(rice.getId(), cotton.getId())))).thenReturn(List.of(cotton, rice));

        call(OWNER, "GET", "/api/cultivation-reports/crops", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response.topCrops[0].cropName").value("Rice"))
                .andExpect(jsonPath("$.response.topCrops[0].profit").value(900))
                .andExpect(jsonPath("$.response.lowCrops[0].cropName").value("Cotton"))
                .andExpect(jsonPath("$.response.lowCrops[0].profit").value(-200));
    }

    private ResultActions call(UUID userId, String method, String url, String body) throws Exception {
        String token = jwtUtil.generateToken(userId.toString(), Set.of("FARMER"), 5);
        var req = request(HttpMethod.valueOf(method), url).header("Authorization", "Bearer " + token);
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(req);
    }

    private String body(String amount, String date) {
        return "{\"cycleId\":\"" + CYCLE + "\",\"amount\":" + amount + ",\"date\":\"" + date + "\"}";
    }

    private Farmer farmer() {
        Farmer farmer = new Farmer();
        farmer.setFarmerId(UUID.randomUUID());
        return farmer;
    }

    private CropMetaData crop(String name) {
        CropMetaData crop = new CropMetaData();
        crop.setId(UUID.randomUUID());
        crop.setCropName(name);
        return crop;
    }

    private InvestmentRepository.DailyTotals investment(LocalDate date, String amount, String remaining) {
        var t = mock(InvestmentRepository.DailyTotals.class);
        when(t.getOnDate()).thenReturn(date);
        when(t.getAmount()).thenReturn(new BigDecimal(amount));
        when(t.getRemaining()).thenReturn(new BigDecimal(remaining));
        return t;
    }

    private CropReturnRepository.DailyTotals harvest(LocalDate date, String amount, String quantity) {
        var t = mock(CropReturnRepository.DailyTotals.class);
        when(t.getOnDate()).thenReturn(date);
        when(t.getAmount()).thenReturn(new BigDecimal(amount));
        when(t.getQuantity()).thenReturn(new BigDecimal(quantity));
        return t;
    }
}
