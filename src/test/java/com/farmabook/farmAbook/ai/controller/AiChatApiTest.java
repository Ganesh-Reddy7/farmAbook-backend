package com.farmabook.farmAbook.ai.controller;

import com.farmabook.farmAbook.cultivation.service.CropReturnService;
import com.farmabook.farmAbook.mandi.dto.CommodityPriceDTO;
import com.farmabook.farmAbook.mandi.dto.MandiOverviewDTO;
import com.farmabook.farmAbook.mandi.service.MandiService;
import com.farmabook.farmAbook.market.dto.MarketSummaryDTO;
import com.farmabook.farmAbook.market.dto.PageDTO;
import com.farmabook.farmAbook.market.enums.TradeSide;
import com.farmabook.farmAbook.market.service.MarketSummaryService;
import com.farmabook.farmAbook.market.service.OrderQueryService;
import com.farmabook.farmAbook.tractor.dto.EquipmentDTO;
import com.farmabook.farmAbook.tractor.dto.TractorActivityDTO;
import com.farmabook.farmAbook.tractor.dto.TractorExpenseDTO;
import com.farmabook.farmAbook.tractor.enums.EquipmentType;
import com.farmabook.farmAbook.tractor.service.TractorActivityService;
import com.farmabook.farmAbook.tractor.service.TractorEquipmentService;
import com.farmabook.farmAbook.tractor.service.TractorExpenseService;
import com.farmabook.farmAbook.ai.service.AssistantAnswersConfig;
import com.farmabook.farmAbook.ai.service.PeriodReader;
import com.farmabook.farmAbook.ai.enums.Topic;
import com.farmabook.farmAbook.ai.service.AssistantService;
import com.farmabook.farmAbook.ai.service.AssistantUnavailableException;
import com.farmabook.farmAbook.ai.service.QuestionReader;
import com.farmabook.farmAbook.ai.service.TopicFinder;
import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.repository.CropMetaDataRepository;
import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.common.config.SecurityConfig;
import com.farmabook.farmAbook.common.security.JwtAuthenticationFilter;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.cultivation.dto.CropProfitDTO;
import com.farmabook.farmAbook.cultivation.dto.FinancialYearReportDTO;
import com.farmabook.farmAbook.cultivation.dto.InvestmentDTO;
import com.farmabook.farmAbook.cultivation.dto.WorkerDTO;
import com.farmabook.farmAbook.cultivation.service.CultivationReportService;
import com.farmabook.farmAbook.cultivation.service.InvestmentService;
import com.farmabook.farmAbook.cultivation.service.ParcelCropCycleService;
import com.farmabook.farmAbook.cultivation.service.WorkerService;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.loan.dto.LoanTransactionDTO;
import com.farmabook.farmAbook.loan.service.LoanService;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Rice made 44,000 profit, cotton lost 500. */
@WebMvcTest(AiController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class, FarmerAccessService.class,
        AssistantAnswersConfig.class, AssistantService.class, QuestionReader.class, PeriodReader.class,
        CropNameService.class})
class AiChatApiTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID RICE = UUID.randomUUID();
    private static final UUID COTTON = UUID.randomUUID();
    private static final int YEAR = FinancialYear.of(LocalDate.now()).startYear();

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private ObjectMapper json;
    @MockitoBean private TopicFinder topicFinder;
    @MockitoBean private FarmerRepository farmerRepository;
    @MockitoBean private CultivationReportService reports;
    @MockitoBean private InvestmentService investments;
    @MockitoBean private WorkerService workers;
    @MockitoBean private ParcelCropCycleService cycles;
    @MockitoBean private LoanService loans;
    @MockitoBean private CropReturnService returns;
    @MockitoBean private TractorActivityService activities;
    @MockitoBean private TractorExpenseService tractorExpenses;
    @MockitoBean private TractorEquipmentService equipment;
    @MockitoBean private MandiService mandi;
    @MockitoBean private MarketSummaryService marketSummary;
    @MockitoBean private OrderQueryService orders;
    @MockitoBean private CropMetaDataRepository crops;

    @BeforeEach
    void setUp() {
        Farmer farmer = new Farmer();
        farmer.setId(1L);
        when(farmerRepository.findByUser_UserId(ME)).thenReturn(Optional.of(farmer));
        when(reports.getAllCropProfits(eq(ME), any())).thenReturn(List.of(
                profit(RICE, "Rice", "52000", "96000"), profit(COTTON, "Diploid Cotton", "46500", "46000")));
        when(reports.getYearlyOverview(eq(ME), anyInt(), anyInt())).thenReturn(List.of(new FinancialYearReportDTO(
                YEAR, new BigDecimal("100000.00"), BigDecimal.ZERO, new BigDecimal("142000.00"), BigDecimal.ZERO,
                new BigDecimal("42000.00"), BigDecimal.ZERO)));
        CropMetaData rice = crop(RICE, "Rice");
        CropMetaData cotton = crop(COTTON, "Diploid Cotton");
        when(crops.findAllById(any())).thenReturn(List.of(rice, cotton));
        when(crops.findAll()).thenReturn(List.of(rice, cotton, crop(UUID.randomUUID(), "Wheat")));
    }

    @Test
    void answersWithTheFiguresOfTheReports() throws Exception {
        when(topicFinder.find("What is my profit?")).thenReturn(Topic.PROFIT);
        JsonNode answer = ask("{\"question\":\" What is my profit? \"}");
        assertThat(answer.at("/topic").asText()).isEqualTo("PROFIT");
        assertThat(answer.at("/year").asInt()).isEqualTo(YEAR);
        assertThat(answer.at("/profit").decimalValue()).isEqualByComparingTo("42000");
        assertThat(answer.at("/rows")).hasSize(2);
    }

    @Test
    void aNamedCropLimitsTheAnswerToIt() throws Exception {
        when(topicFinder.find(any())).thenReturn(Topic.SPENDING);
        JsonNode answer = ask("{\"question\":\"How much did cotton cost last year?\"}");
        assertThat(answer.at("/onlyTheseCrops").asBoolean()).isTrue();
        assertThat(answer.at("/spent").decimalValue()).isEqualByComparingTo("46500");
        assertThat(answer.at("/profit").decimalValue()).isEqualByComparingTo("-500");
        assertThat(answer.at("/rows")).hasSize(1);
        verify(reports).getAllCropProfits(ME, YEAR - 1);
    }

    @Test
    void aCropWithoutRecordsHasNoFigures() throws Exception {
        when(topicFinder.find(any())).thenReturn(Topic.PROFIT);
        JsonNode answer = ask("{\"question\":\"Profit of wheat?\"}");
        assertThat(answer.at("/missingCrop").asText()).isEqualTo("Wheat");
        assertThat(answer.has("profit")).isFalse();
    }

    @Test
    void aQuestionWithACropIsNeverAboutAllYears() throws Exception {
        when(topicFinder.find(any())).thenReturn(Topic.COMPARE);
        assertThat(ask("{\"question\":\"Profit of wheat?\"}").at("/missingCrop").asText()).isEqualTo("Wheat");
        assertThat(ask("{\"question\":\"How good was cotton?\"}").at("/topic").asText()).isEqualTo("CROPS");
        assertThat(ask("{\"question\":\"Better than before?\"}").at("/topic").asText()).isEqualTo("COMPARE");
    }

    @Test
    void theWorstCropComesFirstWhenAsked() throws Exception {
        JsonNode answer = ask("{\"question\":\"Which crop was the worst?\"}");
        assertThat(answer.at("/lowestFirst").asBoolean()).isTrue();
        assertThat(answer.at("/rows/0/cropName").asText()).isEqualTo("Diploid Cotton");
        assertThat(ask("{\"question\":\"Which crop is best?\"}").at("/rows/0/cropName").asText()).isEqualTo("Rice");
    }

    @Test
    void aTopicNeedsNoAi() throws Exception {
        assertThat(ask("{\"topic\":\"CROPS\"}").at("/rows/0/cropName").asText()).isEqualTo("Rice");
        verifyNoInteractions(topicFinder);
    }

    @Test
    void unpaidHasOpenExpensesAndTheirWorkers() throws Exception {
        UUID open = UUID.randomUUID();
        when(investments.getMyInvestments(ME)).thenReturn(List.of(expense(open, 800.0), expense(UUID.randomUUID(), 0.0)));
        when(workers.getWorkersByInvestment(ME, open)).thenReturn(List.of(worker("Lakshmi", false), worker("Ravi", true)));
        JsonNode answer = ask("{\"topic\":\"UNPAID\"}");
        assertThat(answer.at("/unpaid").decimalValue()).isEqualByComparingTo("800");
        assertThat(answer.at("/rows")).hasSize(1);
        assertThat(answer.at("/rows/0/workers").toString()).isEqualTo("[\"Lakshmi\"]");
    }

    @Test
    void loansTakenAndGivenAreNotMixedAndClosedOnesAreLeftOut() throws Exception {
        LoanTransactionDTO closed = loan("Bank", 0, 0);
        closed.setIsClosed(true);
        when(loans.getLoansByFarmerAndType(ME, 1L, false)).thenReturn(List.of(loan("Sharma", 50000, 3000.456), closed));
        when(loans.getLoansByFarmerAndType(ME, 1L, true)).thenReturn(List.of(loan("Suresh", 20000, 800)));
        JsonNode taken = ask("{\"topic\":\"LOANS_TAKEN\"}");
        assertThat(taken.at("/owed").decimalValue()).isEqualByComparingTo("50000");
        assertThat(taken.at("/owedInterest").decimalValue()).isEqualByComparingTo("3000.46");
        assertThat(taken.at("/lent").decimalValue()).isEqualByComparingTo("20000");
        assertThat(taken.at("/rows")).hasSize(1);
        assertThat(taken.toString()).doesNotContain("Suresh");
        assertThat(ask("{\"topic\":\"LOANS_GIVEN\"}").at("/rows/0/name").asText()).isEqualTo("Suresh");
    }

    @Test
    void aMonthListsWhatWasSpentInIt() throws Exception {
        when(topicFinder.find(any())).thenReturn(Topic.SPENDING);
        when(investments.getMyInvestments(ME)).thenReturn(List.of(spent("Rice", "2025-06-16", 800), spent("Rice", "2025-07-01", 90),
                spent(null, "2025-06-30", 200)));
        JsonNode answer = ask("{\"question\":\"What did I spend in June 2025?\"}");
        assertThat(answer.at("/from").asText()).isEqualTo("2025-06-01");
        assertThat(answer.has("year")).isFalse();
        assertThat(answer.at("/spent").decimalValue()).isEqualByComparingTo("1000");
        assertThat(answer.at("/rows")).hasSize(2);
        assertThat(answer.at("/rows/0/date").asText()).isEqualTo("2025-06-30");
        assertThat(ask("{\"question\":\"Spent on rice in June 2025?\"}").at("/spent").decimalValue()).isEqualByComparingTo("800");
    }

    @Test
    void aNameShowsAllThatIsOpenWithThePerson() throws Exception {
        WorkerDTO open = worker("Ravi Kumar", false);
        open.setWage(500.0);
        WorkerDTO done = worker("Ravi Kumar", true);
        done.setWage(300.0);
        when(workers.getMyWorkers(ME)).thenReturn(List.of(open, done, worker("Lakshmi", false)));
        LoanTransactionDTO given = loan("Ravi Kumar", 2000, 100);
        given.setIsGiven(true);
        when(loans.getLoansByFarmer(ME, 1L)).thenReturn(List.of(given, loan("Sharma", 9000, 0)));
        when(activities.getActivitiesByFarmer(ME, 1L)).thenReturn(List.of(job(null, "Ravi Kumar", 900, 400)));
        JsonNode answer = ask("{\"question\":\"How much is open with ravi?\"}");
        assertThat(answer.at("/topic").asText()).isEqualTo("PERSON");
        assertThat(answer.at("/person").asText()).isEqualTo("Ravi Kumar");
        assertThat(answer.at("/paid").decimalValue()).isEqualByComparingTo("300");
        assertThat(answer.at("/unpaid").decimalValue()).isEqualByComparingTo("500");
        assertThat(answer.at("/lent").decimalValue()).isEqualByComparingTo("2000");
        assertThat(answer.at("/due").decimalValue()).isEqualByComparingTo("500");
        assertThat(answer.at("/rows")).hasSize(3);
        assertThat(answer.toString()).doesNotContain("Sharma").doesNotContain("Lakshmi");
        verifyNoInteractions(topicFinder);
    }

    @Test
    void theTractorAndItsEquipment() throws Exception {
        UUID tool = UUID.randomUUID();
        when(equipment.getMine(ME)).thenReturn(List.of(tool(tool, EquipmentType.ROTAVATOR), tool(UUID.randomUUID(), EquipmentType.TRAILER)));
        when(activities.getActivitiesByFarmer(ME, 1L)).thenReturn(List.of(job(tool, "Anil", 900, 400), job(null, "Anil", 100, 0)));
        TractorExpenseDTO fuel = new TractorExpenseDTO();
        fuel.setType("Fuel");
        fuel.setCost(250.0);
        fuel.setLitres(3.0);
        fuel.setExpenseDate(LocalDate.now());
        when(tractorExpenses.getExpensesByFarmer(ME, 1L)).thenReturn(List.of(fuel));
        JsonNode tractor = ask("{\"question\":\"How much did the tractor earn?\"}");
        assertThat(tractor.at("/profit").decimalValue()).isEqualByComparingTo("750");
        assertThat(tractor.at("/fuelCost").decimalValue()).isEqualByComparingTo("250");
        assertThat(tractor.at("/due").decimalValue()).isEqualByComparingTo("600");
        assertThat(tractor.at("/rows")).hasSize(1);
        assertThat(ask("{\"question\":\"Which equipment is best?\"}").at("/rows")).hasSize(2);
        JsonNode one = ask("{\"question\":\"Rotavator income\"}");
        assertThat(one.at("/topic").asText()).isEqualTo("EQUIPMENT");
        assertThat(one.at("/rows")).hasSize(1);
        assertThat(one.at("/rows/0/earned").decimalValue()).isEqualByComparingTo("900");
        verifyNoInteractions(topicFinder);
    }

    @Test
    void mandiPricesOfACropOrOfTheOwnCrops() throws Exception {
        CommodityPriceDTO paddy = price("Paddy(Common)", RICE, false);
        when(mandi.getOverview(ME, null, null)).thenReturn(new MandiOverviewDTO(LocalDate.now(),
                List.of(price("Tomato", null, true), paddy, price("Onion", null, false)), List.of()));
        JsonNode rice = ask("{\"question\":\"Price of paddy today?\"}");
        assertThat(rice.at("/topic").asText()).isEqualTo("MANDI_PRICE");
        assertThat(rice.at("/rows")).hasSize(1);
        assertThat(rice.at("/rows/0/cropName").asText()).isEqualTo("Paddy");
        assertThat(rice.at("/rows/0/name").asText()).isEqualTo("Common");
        assertThat(rice.at("/rows/0/amount").decimalValue()).isEqualByComparingTo("2300");
        assertThat(ask("{\"question\":\"Mandi onion rate\"}").at("/rows/0/cropName").asText()).isEqualTo("Onion");
        assertThat(ask("{\"question\":\"Mandi price of wheat\"}").at("/missingCrop").asText()).isEqualTo("Wheat");
        assertThat(ask("{\"topic\":\"MANDI_PRICE\"}").at("/rows/0/cropName").asText()).as("favorite").isEqualTo("Tomato");
    }

    @Test
    void ordersOfTheMarket() throws Exception {
        when(marketSummary.getMine(ME)).thenReturn(new MarketSummaryDTO(2, 1, 3, new BigDecimal("5000"), 0));
        when(orders.getMine(ME, TradeSide.SELLING, null, 0)).thenReturn(new PageDTO<>(List.of(), false));
        JsonNode answer = ask("{\"question\":\"Any new orders?\"}");
        assertThat(answer.at("/ordersToDo").asInt()).isEqualTo(3);
        assertThat(answer.at("/moneyComing").decimalValue()).isEqualByComparingTo("5000");
        verifyNoInteractions(topicFinder);
    }

    @Test
    void refusesWhatIsNotAQuestion() throws Exception {
        assertThat(call(ME, "{}").getStatus()).isEqualTo(400);
        assertThat(call(ME, "{\"question\":\"  \"}").getStatus()).isEqualTo(400);
        assertThat(call(ME, "{\"question\":\"" + "a".repeat(301) + "\"}").getStatus()).isEqualTo(400);
        assertThat(call(null, "{\"topic\":\"PROFIT\"}").getStatus()).isEqualTo(403);
        assertThat(call(UUID.randomUUID(), "{\"topic\":\"PROFIT\"}").getStatus()).as("not a farmer").isEqualTo(404);
    }

    @Test
    void saysWhenTheAiDoesNotRun() throws Exception {
        when(topicFinder.find(any())).thenThrow(new AssistantUnavailableException());
        MockHttpServletResponse response = call(ME, "{\"question\":\"Profit?\"}");
        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getContentAsString()).contains("The assistant is not available now");
    }

    @Test
    void oneFarmerAsksOneQuestionAtATime() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        when(topicFinder.find("slow")).thenAnswer(i -> {
            started.countDown();
            finish.await(10, TimeUnit.SECONDS);
            return Topic.PROFIT;
        });
        when(topicFinder.find("second")).thenReturn(Topic.PROFIT);
        var first = CompletableFuture.supplyAsync(() -> status("slow"));
        assertThat(started.await(10, TimeUnit.SECONDS)).isTrue();
        assertThat(status("second")).isEqualTo(409);
        finish.countDown();
        assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(200);
        assertThat(status("second")).isEqualTo(200);
    }

    private int status(String question) {
        try {
            return call(ME, "{\"question\":\"" + question + "\"}").getStatus();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private JsonNode ask(String body) throws Exception {
        MockHttpServletResponse response = call(ME, body);
        String text = response.getContentAsString(StandardCharsets.UTF_8);
        assertThat(response.getStatus()).as(text).isEqualTo(200);
        return json.readTree(text).get("response");
    }

    private MockHttpServletResponse call(UUID user, String body) throws Exception {
        var request = post("/api/ai/chat").contentType(MediaType.APPLICATION_JSON).content(body);
        if (user != null) {
            request.header("Authorization", "Bearer " + jwtUtil.generateToken(user.toString(), Set.of("FARMER"), 5));
        }
        return mockMvc.perform(request).andReturn().getResponse();
    }

    private CropProfitDTO profit(UUID id, String name, String spent, String earned) {
        BigDecimal in = new BigDecimal(spent);
        BigDecimal out = new BigDecimal(earned);
        return new CropProfitDTO(id, name, name, in, out, BigDecimal.ZERO, out.subtract(in));
    }

    private CropMetaData crop(UUID id, String name) {
        CropMetaData crop = new CropMetaData();
        crop.setId(id);
        crop.setCropName(name);
        crop.setVernacularNames(Map.of());
        return crop;
    }

    private InvestmentDTO spent(String crop, String date, double amount) {
        InvestmentDTO dto = new InvestmentDTO();
        dto.setInvestmentId(UUID.randomUUID());
        dto.setCropName(crop);
        dto.setDate(date);
        dto.setAmount(amount);
        return dto;
    }

    private TractorActivityDTO job(UUID equipmentId, String client, double earned, double paid) {
        TractorActivityDTO dto = new TractorActivityDTO();
        dto.setEquipmentId(equipmentId);
        dto.setClientName(client);
        dto.setActivityDate(LocalDate.now());
        dto.setAmountEarned(earned);
        dto.setAmountPaid(paid);
        dto.setAmountRemaining(earned - paid);
        return dto;
    }

    private EquipmentDTO tool(UUID id, EquipmentType type) {
        return new EquipmentDTO(id, type, null, null, null, 0, 0, null, null, null, null, null, 0, null);
    }

    private CommodityPriceDTO price(String name, UUID crop, boolean followed) {
        return new CommodityPriceDTO(UUID.randomUUID(), name, null, crop, List.of(), 4, new BigDecimal("2000"),
                new BigDecimal("2300"), new BigDecimal("2500"), BigDecimal.TEN,
                new BigDecimal("0.4"), 4, LocalDate.now(), followed);
    }

    private InvestmentDTO expense(UUID id, double remaining) {
        InvestmentDTO dto = new InvestmentDTO();
        dto.setInvestmentId(id);
        dto.setRemainingAmount(remaining);
        dto.setDate("2026-06-16");
        return dto;
    }

    private WorkerDTO worker(String name, boolean paid) {
        WorkerDTO dto = new WorkerDTO();
        dto.setName(name);
        dto.setPaymentDone(paid);
        return dto;
    }

    private LoanTransactionDTO loan(String source, double principal, double interest) {
        LoanTransactionDTO dto = new LoanTransactionDTO();
        dto.setSource(source);
        dto.setRemainingPrincipal(principal);
        dto.setCurrentInterest(interest);
        return dto;
    }
}
