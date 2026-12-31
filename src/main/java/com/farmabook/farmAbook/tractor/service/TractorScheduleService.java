package com.farmabook.farmAbook.tractor.service;

import com.farmabook.farmAbook.tractor.dto.BookingJobDTO;
import com.farmabook.farmAbook.tractor.dto.CreateScheduleRequest;
import com.farmabook.farmAbook.tractor.dto.TractorScheduleResponse;
import com.farmabook.farmAbook.tractor.enums.TractorScheduleStatus;

import java.util.List;
import java.util.UUID;

public interface TractorScheduleService {

    void createSchedule(UUID userId, CreateScheduleRequest request);

    List<TractorScheduleResponse> getSchedulesByFarmer(UUID userId, Long farmerId);

    List<TractorScheduleResponse> getSchedulesByFarmer(UUID userId, Long farmerId, TractorScheduleStatus status);
    /** Null when the booking has no job here, for example because the user had no tractor. */
    BookingJobDTO getJobOfBooking(UUID userId, UUID bookingId);

    TractorScheduleResponse updateScheduleStatus(UUID userId, Long scheduleId, TractorScheduleStatus newStatus);


}
