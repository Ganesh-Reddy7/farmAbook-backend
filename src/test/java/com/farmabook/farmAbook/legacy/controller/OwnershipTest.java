package com.farmabook.farmAbook.legacy.controller;

import com.farmabook.farmAbook.ai.controller.AiController;
import com.farmabook.farmAbook.ai.service.AiClientService;
import com.farmabook.farmAbook.common.config.SecurityConfig;
import com.farmabook.farmAbook.common.security.JwtAuthenticationFilter;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.cultivation.entity.Investment;
import com.farmabook.farmAbook.cultivation.repository.InvestmentRepository;
import com.farmabook.farmAbook.farmer.controller.FarmerController;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.farmer.service.FarmerService;
import com.farmabook.farmAbook.identity.controller.UserController;
import com.farmabook.farmAbook.identity.service.UserPhotoService;
import com.farmabook.farmAbook.identity.service.UserService;
import com.farmabook.farmAbook.legacy.entity.Crop;
import com.farmabook.farmAbook.legacy.entity.ReturnEntry;
import com.farmabook.farmAbook.legacy.repository.CropRepository;
import com.farmabook.farmAbook.legacy.repository.ReturnEntryRepository;
import com.farmabook.farmAbook.legacy.service.CropService;
import com.farmabook.farmAbook.legacy.service.ReportService;
import com.farmabook.farmAbook.legacy.service.ReturnEntryService;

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

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Farmer 1 owns crop 10, investment 20 and the returns 30 and 31 (31 only through the investment).
 * Farmer 2 owns crop 11 and must not reach anything of farmer 1.
 */
@WebMvcTest({CropController.class, ReturnEntryController.class, ReportController.class, FarmerController.class,
        UserController.class, AiController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class, FarmerAccessService.class,
        CropService.class, ReturnEntryService.class, ReportService.class})
class OwnershipTest {

    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID ADMIN = UUID.fromString("00000000-0000-0000-0000-000000000003");

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;
    @MockitoBean private FarmerRepository farmerRepository;
    @MockitoBean private CropRepository cropRepository;
    @MockitoBean private InvestmentRepository investmentRepository;
    @MockitoBean private ReturnEntryRepository returnRepository;
    @MockitoBean private FarmerService farmerService;
    @MockitoBean private UserService userService;
    @MockitoBean private AiClientService aiClientService;
    @MockitoBean private UserPhotoService userPhotoService;

    @BeforeEach
    void setUp() {
        Farmer owner = farmer(1L);
        Farmer other = farmer(2L);
        when(farmerRepository.findByUser_UserId(OWNER)).thenReturn(Optional.of(owner));
        when(farmerRepository.findByUser_UserId(OTHER)).thenReturn(Optional.of(other));
        Crop rice = crop(10L, owner);
        crop(11L, other);

        Investment investment = new Investment();
        investment.setId(20L);
        investment.setFarmer(owner);
        investment.setDate(LocalDate.now());
        when(investmentRepository.findById(20L)).thenReturn(Optional.of(investment));
        when(investmentRepository.findByFarmerId(1L)).thenReturn(List.of(investment));

        ReturnEntry direct = new ReturnEntry();
        direct.setId(30L);
        direct.setFarmer(owner);
        direct.setAmount(100.0);
        direct.setCrop(rice);
        ReturnEntry throughInvestment = new ReturnEntry();
        throughInvestment.setId(31L);
        throughInvestment.setInvestment(investment);
        when(returnRepository.findById(30L)).thenReturn(Optional.of(direct));
        when(returnRepository.findById(31L)).thenReturn(Optional.of(throughInvestment));
        when(returnRepository.findByFarmerId(1L)).thenReturn(List.of(direct));
        when(returnRepository.findByFarmerIdAndDateBetween(eq(1L), any(), any())).thenReturn(List.of(direct));

        when(cropRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(returnRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            POST   | /api/crops                                                          | crop
            GET    | /api/crops/farmer/1                                                 |
            GET    | /api/crops/farmer/1/range?startDate=2026-01-01&endDate=2026-02-01   |
            GET    | /api/crops/farmer/1/financial-year/2026                             |
            GET    | /api/crops/farmer/1/dropdown/fy/2026                                |
            GET    | /api/crops/1/crops/returns?year=2026                                |
            GET    | /api/crops/1                                                        |
            POST   | /api/returns                                                        | return
            GET    | /api/returns/farmer/1/crop/10/returns?year=2026                     |
            GET    | /api/returns/30                                                     |
            GET    | /api/returns/31                                                     |
            GET    | /api/returns/investment/20                                          |
            GET    | /api/returns/farmer/1                                               |
            DELETE | /api/returns/30                                                     |
            DELETE | /api/returns/31                                                     |
            POST   | /api/returns/farmer/1                                               | return
            GET    | /api/returns/farmer/1/returns/yearly                                |
            POST   | /api/reports/farmer                                                 | report
            POST   | /api/reports/farmer/quarterly?farmerId=1&year=2026&quarter=1        |
            POST   | /api/reports/farmer/yearly?farmerId=1&year=2026                     |
            POST   | /api/reports/farmer/seasonal?farmerId=1&year=2026&season=summer     |
            GET    | /api/reports/farmer/1/overview                                      |
            GET    | /api/farmers/1                                                      |
            GET    | /api/users/00000000-0000-0000-0000-000000000001                     |
            """)
    void onlyTheOwnerIsAllowed(String method, String url, String body) throws Exception {
        assertThat(call(OTHER, "FARMER", method, url, body)).isEqualTo(403);
        assertThat(call(null, null, method, url, body)).isEqualTo(403);
        verify(cropRepository, never()).save(any());
        verify(returnRepository, never()).save(any());
        verify(returnRepository, never()).delete(any());

        assertThat(call(OWNER, "FARMER", method, url, body)).isBetween(200, 204);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            GET    | /api/farmers                                     |
            POST   | /api/farmers                                     | farmer
            DELETE | /api/farmers/1                                   |
            POST   | /api/ai/chat                                     | chat
            GET    | /api/users                                       |
            DELETE | /api/users/00000000-0000-0000-0000-000000000001  |
            """)
    void onlyAdminsListAndDelete(String method, String url, String body) throws Exception {
        for (String role : List.of("FARMER", "BUYER", "QUALITY_INSPECTOR")) {
            assertThat(call(OWNER, role, method, url, body)).as(role).isEqualTo(403);
        }
        verify(farmerService, never()).deleteFarmer(anyLong());
        verify(userService, never()).deleteUser(any());
        verify(aiClientService, never()).getAiResponse(any(), any());

        assertThat(call(ADMIN, "ADMIN", method, url, body)).isBetween(200, 204);
    }

    @Test
    void anAdminSeesAFarmerAndAUser() throws Exception {
        assertThat(call(ADMIN, "ADMIN", "GET", "/api/farmers/1", null)).isEqualTo(200);
        assertThat(call(ADMIN, "ADMIN", "GET", "/api/users/" + OWNER, null)).isEqualTo(200);
    }

    @Test
    void aReturnCannotBeAddedToTheCropOfAnotherFarmer() throws Exception {
        assertThat(call(OWNER, "FARMER", "POST", "/api/returns", "returnOtherCrop")).isEqualTo(403);
        assertThat(call(OWNER, "FARMER", "POST", "/api/returns/farmer/1", "returnOtherCrop")).isEqualTo(403);
        verify(returnRepository, never()).save(any());
    }

    @Test
    void theListOfReturnsHasOnlyTheOwnOnes() throws Exception {
        assertThat(body(OWNER, "/api/returns")).contains("\"id\":30");
        assertThat(body(OTHER, "/api/returns")).isEqualTo("[]");
        verify(returnRepository, never()).findAll();
    }

    @Test
    void personalDetailsNeedALogin() throws Exception {
        assertThat(call(null, null, "PATCH", "/api/farmers/updatePersonalDetails", "farmer")).isEqualTo(403);
        verify(farmerService, never()).completePersonalDetails(any(), any());
    }

    private String body(UUID user, String url) throws Exception {
        return mockMvc.perform(request(HttpMethod.GET, url).header("Authorization", token(user, "FARMER")))
                .andReturn().getResponse().getContentAsString();
    }

    private int call(UUID user, String role, String method, String url, String body) throws Exception {
        var req = request(HttpMethod.valueOf(method), url);
        if (user != null) req.header("Authorization", token(user, role));
        if (body != null) req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        return mockMvc.perform(req).andReturn().getResponse().getStatus();
    }

    private String token(UUID user, String role) {
        return "Bearer " + jwtUtil.generateToken(user.toString(), Set.of(role), 5);
    }

    private String json(String body) {
        String entry = "{\"farmerId\":1,\"description\":\"Sold\",\"amount\":100,\"date\":\"2026-06-01\",\"cropId\":";
        return switch (body) {
            case "crop" -> "{\"farmerId\":1,\"name\":\"Rice\",\"area\":2,\"date\":\"2026-06-01\"}";
            case "return" -> entry + "10}";
            case "returnOtherCrop" -> entry + "11}";
            case "report" -> "{\"farmerId\":1,\"startDate\":\"2026-01-01\",\"endDate\":\"2026-06-01\"}";
            case "chat" -> "{\"userId\":1,\"query\":\"Profit?\"}";
            case "farmer" -> "{\"name\":\"Ramesh\",\"location\":\"Mallapur\",\"phoneNumber\":\"9000000001\"}";
            default -> throw new IllegalArgumentException(body);
        };
    }

    private Crop crop(Long id, Farmer farmer) {
        Crop crop = new Crop();
        crop.setId(id);
        crop.setFarmer(farmer);
        when(cropRepository.findById(id)).thenReturn(Optional.of(crop));
        return crop;
    }

    private Farmer farmer(Long id) {
        Farmer farmer = new Farmer();
        farmer.setId(id);
        return farmer;
    }
}
