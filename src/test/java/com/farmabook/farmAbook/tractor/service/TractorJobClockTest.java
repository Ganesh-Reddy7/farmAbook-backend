package com.farmabook.farmAbook.tractor.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.tractor.dto.DieselPriceDTO;
import com.farmabook.farmAbook.tractor.dto.TractorScheduleResponse;
import com.farmabook.farmAbook.tractor.entity.TractorSchedule;
import com.farmabook.farmAbook.tractor.enums.TractorScheduleStatus;
import com.farmabook.farmAbook.tractor.repository.TractorScheduleRepository;
import com.farmabook.farmAbook.tractor.service.impl.TractorScheduleServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static com.farmabook.farmAbook.tractor.enums.TractorScheduleStatus.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TractorJobClockTest {

    private final TractorScheduleRepository repository = mock(TractorScheduleRepository.class);
    private final TractorFuelService fuel = mock(TractorFuelService.class);
    private final TractorScheduleServiceImpl service = new TractorScheduleServiceImpl(
            repository, null, null, fuel, mock(FarmerAccessService.class), null, null, null, null);
    private final TractorSchedule job = new TractorSchedule();

    @BeforeEach
    void setUp() {
        job.setId(1L);
        job.setExpectedFuelLitres(BigDecimal.ONE);
        when(fuel.priceFor(any())).thenReturn(new DieselPriceDTO(BigDecimal.TEN, DieselPriceDTO.Source.USUAL, null, null));
        when(repository.findById(1L)).thenReturn(Optional.of(job));
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private TractorScheduleResponse move(TractorScheduleStatus status) {
        return service.updateScheduleStatus(UUID.randomUUID(), 1L, status);
    }

    private void minutesPass(int minutes) {
        if (job.getClockStartedAt() != null) job.setClockStartedAt(job.getClockStartedAt().minusMinutes(minutes));
    }

    @Test
    void breaksDoNotCount() {
        job.setStatus(PENDING);
        assertThat(move(IN_PROGRESS).getElapsedSeconds()).isCloseTo(0, within(2L));
        minutesPass(30);
        assertThat(move(PAUSED).getElapsedSeconds()).isCloseTo(1800, within(2L));
        assertThat(job.getClockStartedAt()).isNull();
        minutesPass(45);
        assertThat(move(IN_PROGRESS).getElapsedSeconds()).isCloseTo(1800, within(2L));
        minutesPass(10);
        assertThat(move(COMPLETED).getElapsedSeconds()).isNull();
        assertThat(job.getWorkedSeconds()).isCloseTo(2400, within(3L));
    }

    @Test
    void aJobStartedBeforePausingWasPossibleKeepsItsTime() {
        job.setStatus(IN_PROGRESS);
        job.setUpdatedAt(LocalDateTime.now().minusHours(1));
        assertThat(move(PAUSED).getElapsedSeconds()).isCloseTo(3600, within(2L));
    }

    @Test
    void theSameButtonTwiceChangesNothing() {
        job.setStatus(PAUSED);
        job.setWorkedSeconds(60);
        assertThat(move(PAUSED).getElapsedSeconds()).isEqualTo(60);
        verify(repository, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({"PENDING, PAUSED", "PENDING, COMPLETED", "PAUSED, PENDING", "COMPLETED, IN_PROGRESS",
            "COMPLETED, COMPLETED", "CANCELLED, PAUSED"})
    void refusesOtherSteps(TractorScheduleStatus from, TractorScheduleStatus to) {
        job.setStatus(from);
        assertThatThrownBy(() -> move(to)).isInstanceOf(BusinessRuleException.class);
        assertThat(job.getStatus()).isEqualTo(from);
    }
}
