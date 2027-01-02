package com.farmabook.farmAbook.cultivation.controller;

import com.farmabook.farmAbook.booking.service.BookingQueryService;
import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.common.config.SecurityConfig;
import com.farmabook.farmAbook.common.security.JwtAuthenticationFilter;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.cultivation.entity.Investment;
import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.cultivation.entity.Worker;
import com.farmabook.farmAbook.cultivation.repository.InvestmentRepository;
import com.farmabook.farmAbook.cultivation.repository.ParcelCropCycleRepository;
import com.farmabook.farmAbook.cultivation.repository.WorkerRepository;
import com.farmabook.farmAbook.cultivation.service.CropCycleTotalsService;
import com.farmabook.farmAbook.cultivation.service.InvestmentService;
import com.farmabook.farmAbook.exchange.service.DealQueryService;
import com.farmabook.farmAbook.livestock.service.RequestQueryService;
import com.farmabook.farmAbook.shop.service.ShopOrderQueryService;
import com.farmabook.farmAbook.storage.service.StorageBookingQueryService;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.land.entity.Parcel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InvestmentController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class, InvestmentService.class,
        CropNameService.class})
class InvestmentPaymentApiTest {

    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();
    private static final UUID CYCLE = UUID.randomUUID();
    private static final UUID INVESTMENT = UUID.randomUUID();

    @Autowired private MockMvc mockMvc;
    @MockitoBean private DealQueryService dealQueryService;
    @MockitoBean private StorageBookingQueryService storageBookingQueryService;
    @MockitoBean private ShopOrderQueryService shopOrderQueryService;
    @MockitoBean private RequestQueryService livestockRequestQueryService;
    @MockitoBean private FarmerRepository farmerRepository;
    @MockitoBean private InvestmentRepository investmentRepository;
    @MockitoBean private WorkerRepository workerRepository;
    @MockitoBean private ParcelCropCycleRepository cycleRepository;
    @MockitoBean private CropCycleTotalsService totalsService;
    @MockitoBean private BookingQueryService bookingQueryService;

    private final ParcelCropCycle cycle = new ParcelCropCycle();
    private final Investment investment = new Investment();

    @BeforeEach
    void setUp() {
        Farmer owner = farmer(OWNER);
        farmer(OTHER);
        Parcel parcel = new Parcel();
        parcel.setFarmer(owner);
        CropMetaData crop = new CropMetaData();
        crop.setCropName("Rice");
        cycle.setCycleId(CYCLE);
        cycle.setParcel(parcel);
        cycle.setCrop(crop);
        when(cycleRepository.findByCycleId(CYCLE)).thenReturn(Optional.of(cycle));

        investment.setInvestmentId(INVESTMENT);
        investment.setFarmer(owner);
        investment.setCropCycle(cycle);
        investment.setAmount(1000.0);
        investment.setRemainingAmount(1000.0);
        when(investmentRepository.findByInvestmentId(INVESTMENT)).thenReturn(Optional.of(investment));
        when(investmentRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void anExpenseWithoutWorkersCanBePaidAndUnpaid() throws Exception {
        setPaid(OWNER, true).andExpect(status().isOk()).andExpect(jsonPath("$.response.remainingAmount").value(0));
        setPaid(OWNER, false).andExpect(status().isOk()).andExpect(jsonPath("$.response.remainingAmount").value(1000));
        verify(totalsService, org.mockito.Mockito.times(2)).recalculate(cycle);
    }

    @Test
    void payingAnInvestmentPaysItsWorkers() throws Exception {
        Worker paid = worker(300.0, true);
        Worker unpaid = worker(500.0, false);
        when(workerRepository.findByInvestment_InvestmentId(INVESTMENT)).thenReturn(List.of(paid, unpaid));

        setPaid(OWNER, true).andExpect(jsonPath("$.response.remainingAmount").value(0));
        assertThat(List.of(paid, unpaid)).allMatch(Worker::isPaymentDone);

        setPaid(OWNER, false).andExpect(jsonPath("$.response.remainingAmount").value(800));
        assertThat(List.of(paid, unpaid)).noneMatch(Worker::isPaymentDone);
    }

    @Test
    void otherFarmersAndDeletedInvestmentsAreRejected() throws Exception {
        setPaid(OTHER, true).andExpect(status().isForbidden());
        investment.setIsActive(false);
        setPaid(OWNER, true).andExpect(status().isNotFound());
        verify(investmentRepository, never()).save(any());
        verify(workerRepository, never()).saveAll(any());
    }

    @Test
    void loginIsRequired() throws Exception {
        mockMvc.perform(patch("/api/investments/" + INVESTMENT + "/payment").param("paymentDone", "true"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void anExpenseIsUnpaidUnlessItSaysOtherwise() throws Exception {
        create("{\"cycleId\":\"%s\",\"date\":\"2026-06-16\"}").andExpect(jsonPath("$.response.remainingAmount").value(250));
        create("{\"cycleId\":\"%s\",\"date\":\"2026-06-16\",\"paid\":true}")
                .andExpect(jsonPath("$.response.amount").value(250))
                .andExpect(jsonPath("$.response.remainingAmount").value(0));
    }

    private ResultActions create(String body) throws Exception {
        return mockMvc.perform(post("/api/investments").param("amount", "250").with(user(OWNER))
                .contentType(MediaType.APPLICATION_JSON).content(body.formatted(CYCLE))).andExpect(status().isCreated());
    }

    private ResultActions setPaid(UUID userId, boolean paid) throws Exception {
        return mockMvc.perform(patch("/api/investments/" + INVESTMENT + "/payment")
                .param("paymentDone", String.valueOf(paid)).with(user(userId)));
    }

    private static RequestPostProcessor user(UUID userId) {
        return authentication(new UsernamePasswordAuthenticationToken(userId, null, List.of()));
    }

    private Farmer farmer(UUID userId) {
        Farmer farmer = new Farmer();
        farmer.setFarmerId(UUID.randomUUID());
        when(farmerRepository.findByUser_UserId(userId)).thenReturn(Optional.of(farmer));
        return farmer;
    }

    private static Worker worker(double wage, boolean paid) {
        Worker worker = new Worker();
        worker.setWage(wage);
        worker.setPaymentDone(paid);
        return worker;
    }
}
