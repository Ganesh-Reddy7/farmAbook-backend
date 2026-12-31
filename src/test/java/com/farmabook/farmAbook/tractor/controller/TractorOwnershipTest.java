package com.farmabook.farmAbook.tractor.controller;

import com.farmabook.farmAbook.booking.service.BookingService;
import com.farmabook.farmAbook.common.config.SecurityConfig;
import com.farmabook.farmAbook.common.security.JwtAuthenticationFilter;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.tractor.entity.Tractor;
import com.farmabook.farmAbook.tractor.entity.TractorActivity;
import com.farmabook.farmAbook.tractor.entity.TractorClient;
import com.farmabook.farmAbook.tractor.entity.TractorEquipment;
import com.farmabook.farmAbook.tractor.entity.TractorExpense;
import com.farmabook.farmAbook.tractor.entity.TractorFuelCheck;
import com.farmabook.farmAbook.tractor.entity.TractorSchedule;
import com.farmabook.farmAbook.tractor.enums.ClientType;
import com.farmabook.farmAbook.tractor.enums.EquipmentType;
import com.farmabook.farmAbook.tractor.enums.TractorScheduleStatus;
import com.farmabook.farmAbook.tractor.repository.TractorActivityRepository;
import com.farmabook.farmAbook.tractor.repository.TractorClientRepository;
import com.farmabook.farmAbook.tractor.repository.TractorEquipmentRepository;
import com.farmabook.farmAbook.tractor.repository.TractorExpenseRepository;
import com.farmabook.farmAbook.tractor.repository.TractorFuelCheckRepository;
import com.farmabook.farmAbook.tractor.repository.TractorRepository;
import com.farmabook.farmAbook.tractor.repository.TractorScheduleRepository;
import com.farmabook.farmAbook.tractor.service.MachineOfferService;
import com.farmabook.farmAbook.tractor.service.MachineRents;
import com.farmabook.farmAbook.tractor.service.TractorActivityService;
import com.farmabook.farmAbook.tractor.service.TractorClientService;
import com.farmabook.farmAbook.tractor.service.TractorEquipmentService;
import com.farmabook.farmAbook.tractor.service.TractorExpenseService;
import com.farmabook.farmAbook.tractor.service.TractorFuelService;
import com.farmabook.farmAbook.tractor.service.TractorService;
import com.farmabook.farmAbook.tractor.service.DieselPriceStore;
import com.farmabook.farmAbook.tractor.service.impl.TractorScheduleServiceImpl;
import com.farmabook.farmAbook.tractor.service.BookingJobs;

import org.junit.jupiter.api.BeforeEach;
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

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Farmer 1 owns tractor 10, client 11, activity 12, schedule 13, expense 14 and equipment OWN_TOOL.
 * Farmer 2 owns tractor 20, client 21 and equipment OTHER_TOOL.
 */
@WebMvcTest({TractorController.class, TractorActivityController.class, TractorClientController.class,
        TractorExpenseController.class, TractorScheduleController.class, TractorEquipmentController.class,
        TractorFuelController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class, FarmerAccessService.class,
        TractorService.class, TractorActivityService.class, TractorClientService.class, TractorExpenseService.class,
        TractorScheduleServiceImpl.class, TractorFuelService.class, TractorEquipmentService.class})
class TractorOwnershipTest {

    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    private static final String OWN_TOOL = "00000000-0000-0000-0000-000000000001";
    private static final String OTHER_TOOL = "00000000-0000-0000-0000-000000000002";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;
    @MockitoBean private MachineRents machineRents;
    @MockitoBean private MachineOfferService machineOfferService;
    @MockitoBean private BookingJobs bookingJobs;
    @MockitoBean private BookingService bookingService;
    @MockitoBean private FarmerRepository farmerRepository;
    @MockitoBean private TractorRepository tractorRepository;
    @MockitoBean private TractorActivityRepository activityRepository;
    @MockitoBean private TractorClientRepository clientRepository;
    @MockitoBean private TractorExpenseRepository expenseRepository;
    @MockitoBean private TractorScheduleRepository scheduleRepository;
    @MockitoBean private TractorEquipmentRepository equipmentRepository;
    @MockitoBean private DieselPriceStore dieselPrices;
    @MockitoBean private TractorFuelCheckRepository checkRepository;

    @BeforeEach
    void setUp() {
        Farmer owner = farmer(1L, OWNER);
        Farmer other = farmer(2L, OTHER);
        Tractor tractor = tractor(10L, owner);
        tractor(20L, other);
        client(11L, owner);
        client(21L, other);
        equipment(OWN_TOOL, owner);
        equipment(OTHER_TOOL, other);

        TractorActivity activity = new TractorActivity();
        activity.setId(12L);
        activity.setFarmer(owner);
        activity.setTractor(tractor);
        activity.setAmountEarned(100.0);
        when(activityRepository.findById(12L)).thenReturn(Optional.of(activity));

        TractorFuelCheck check = new TractorFuelCheck();
        check.setTractor(tractor);
        when(checkRepository.findById(UUID.fromString("00000000-0000-0000-0000-000000000005"))).thenReturn(Optional.of(check));

        TractorExpense expense = new TractorExpense();
        expense.setId(14L);
        expense.setFarmer(owner);
        expense.setType("Fuel");
        when(expenseRepository.findById(14L)).thenReturn(Optional.of(expense));

        TractorSchedule schedule = new TractorSchedule();
        schedule.setId(13L);
        schedule.setFarmerId(1L);
        schedule.setStatus(TractorScheduleStatus.PENDING);
        schedule.setExpectedFuelLitres(BigDecimal.ONE);
        when(scheduleRepository.findById(13L)).thenReturn(Optional.of(schedule));

        when(tractorRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(activityRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(clientRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(expenseRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(scheduleRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            POST   | /api/tractor/addTractor                                             | body
            GET    | /api/tractor/farmer/1/getTractorDetails                             |
            GET    | /api/tractor/farmer/1                                               |
            GET    | /api/tractor/10                                                     |
            GET    | /api/tractor/yearly-stats?farmerId=1&startYear=2025&endYear=2026    |
            GET    | /api/tractor/monthly?farmerId=1&year=2026&tractorId=10              |
            DELETE | /api/tractor/10                                                     |
            POST   | /api/tractor-activities/create                                      | body
            POST   | /api/tractor-activities/add-payment?activityId=12&paymentAmount=5   |
            GET    | /api/tractor-activities/tractor/10                                  |
            GET    | /api/tractor-activities/farmer/1                                    |
            GET    | /api/tractor-activities/trend/range/1?startYear=2025&endYear=2026   |
            GET    | /api/tractor-activities/farmer/year-month-wise/1/activities         |
            DELETE | /api/tractor-activities/12                                          |
            POST   | /api/tractor-clients                                                | body
            GET    | /api/tractor-clients/farmer/1                                       |
            GET    | /api/tractor-clients/client/11/activities                           |
            DELETE | /api/tractor-clients/11                                             |
            POST   | /api/tractor-expenses                                               | body
            GET    | /api/tractor-expenses/farmer/1                                      |
            GET    | /api/tractor-expenses/tractor/10                                    |
            GET    | /api/tractor-expenses/expense-trend-range?farmerId=1&startYear=2025&endYear=2026 |
            GET    | /api/tractor-expenses/farmer/1/summary                              |
            GET    | /api/tractor-expenses/farmer/year-month-wise/1                      |
            POST   | /api/tractor/schedule                                               | body
            GET    | /api/tractor/schedule/farmer/1                                      |
            GET    | /api/tractor/schedule/farmer/status/1                               |
            PATCH  | /api/tractor/schedule/13/updateStatus?status=IN_PROGRESS            |
            PUT    | /api/tractor-equipment/00000000-0000-0000-0000-000000000001         | body
            DELETE | /api/tractor-equipment/00000000-0000-0000-0000-000000000001         |
            PUT    | /api/tractor-activities/12/equipment                                | body
            PUT    | /api/tractor-activities/12/fuel                                     | body
            GET    | /api/tractor-fuel?tractorId=10                                      |
            POST   | /api/tractor-fuel/checks                                            | body
            DELETE | /api/tractor-fuel/checks/00000000-0000-0000-0000-000000000005       |
            PUT    | /api/tractor-fuel/purchases/14                                      | body
            """)
    void ownerIsAllowedAndOtherFarmerIsForbidden(String method, String url, String body) throws Exception {
        String json = body == null ? null : json(1, 10, 11, url.contains("equipment/") ? "PLOUGH" : "FUEL");

        call(OTHER, method, url, json).andExpect(status().isForbidden());
        verifyNothingChanged();

        call(OWNER, method, url, json).andExpect(status().is2xxSuccessful());
    }

    // Farmer 1 sends their own farmerId but points at farmer 2's tractor or client
    @ParameterizedTest
    @CsvSource({
            "/api/tractor-activities/create, 20, 11",
            "/api/tractor-activities/create, 10, 21",
            "/api/tractor-expenses,          20, 11",
            "/api/tractor/schedule,          20, 11",
            "/api/tractor/schedule,          10, 21",
    })
    void ownFarmerIdWithSomeoneElsesTractorOrClientIsForbidden(String url, long tractorId, long clientId)
            throws Exception {
        call(OWNER, "POST", url, json(1, tractorId, clientId, "FUEL")).andExpect(status().isForbidden());
        verifyNothingChanged();
    }

    @ParameterizedTest
    @CsvSource({"POST, /api/tractor-activities/create", "POST, /api/tractor-expenses", "PUT, /api/tractor-activities/12/equipment",
            "POST, /api/tractor/schedule"})
    void someoneElsesEquipmentIsForbidden(String method, String url) throws Exception {
        String json = """
                {"farmerId":1,"tractorId":10,"equipmentId":"%s","amountEarned":100,"cost":10,
                 "clientId":11,"area":1,"areaUnit":"ACRE","ratePerAcre":10,
                 "jobType":"PLOUGH","scheduleDateTime":"2026-12-30T09:00:00"}""".formatted(OTHER_TOOL);
        call(OWNER, method, url, json).andExpect(status().isForbidden());
        verifyNothingChanged();
    }

    @ParameterizedTest
    @CsvSource({"/api/tractor-activities/create", "/api/tractor-expenses"})
    void needsATractorOrEquipment(String url) throws Exception {
        call(OWNER, "POST", url, "{\"farmerId\":1,\"amountEarned\":100}").andExpect(status().isConflict());
        verifyNothingChanged();
        call(OWNER, "POST", url, "{\"farmerId\":1,\"amountEarned\":100,\"equipmentId\":\"%s\"}".formatted(OWN_TOOL))
                .andExpect(status().isOk());
    }

    private void verifyNothingChanged() {
        verify(tractorRepository, never()).save(any());
        verify(tractorRepository, never()).deleteById(anyLong());
        verify(activityRepository, never()).save(any());
        verify(activityRepository, never()).deleteById(anyLong());
        verify(clientRepository, never()).save(any());
        verify(clientRepository, never()).delete(any());
        verify(expenseRepository, never()).save(any());
        verify(checkRepository, never()).save(any());
        verify(checkRepository, never()).delete(any());
        verify(scheduleRepository, never()).save(any());
    }

    private ResultActions call(UUID userId, String method, String url, String json) throws Exception {
        String token = jwtUtil.generateToken(userId.toString(), Set.of("FARMER"), 5);
        var req = request(HttpMethod.valueOf(method), url).header("Authorization", "Bearer " + token);
        if (json != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mockMvc.perform(req);
    }

    // One body with the fields every create endpoint needs; unknown fields are ignored
    private String json(long farmerId, long tractorId, long clientId, String type) {
        return """
                {"farmerId":%d,"tractorId":%d,"clientId":%d,"name":"Test","type":"%s","cost":10,"litres":2,"kind":"LOST",
                 "amountEarned":100,"area":1,"areaUnit":"ACRE","ratePerAcre":10,"jobType":"PLOUGH",
                 "scheduleDateTime":"2026-12-22T10:00:00"}
                """.formatted(farmerId, tractorId, clientId, type);
    }

    private Farmer farmer(Long id, UUID userId) {
        Farmer farmer = new Farmer();
        farmer.setId(id);
        when(farmerRepository.findByUser_UserId(userId)).thenReturn(Optional.of(farmer));
        return farmer;
    }

    private Tractor tractor(Long id, Farmer farmer) {
        Tractor tractor = new Tractor();
        tractor.setId(id);
        tractor.setFarmer(farmer);
        when(tractorRepository.findById(id)).thenReturn(Optional.of(tractor));
        return tractor;
    }

    private void equipment(String id, Farmer farmer) {
        TractorEquipment equipment = new TractorEquipment();
        equipment.setId(UUID.fromString(id));
        equipment.setFarmer(farmer);
        equipment.setType(EquipmentType.PLOUGH);
        when(equipmentRepository.findById(equipment.getId())).thenReturn(Optional.of(equipment));
    }

    private void client(Long id, Farmer farmer) {
        TractorClient client = new TractorClient();
        client.setId(id);
        client.setFarmer(farmer);
        client.setName("Client " + id);
        client.setClientType(ClientType.NORMAL);
        when(clientRepository.findById(id)).thenReturn(Optional.of(client));
    }
}
