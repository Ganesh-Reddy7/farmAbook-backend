package com.farmabook.farmAbook.tractor.service;

import java.util.List;
import java.util.UUID;
import com.farmabook.farmAbook.tractor.dto.*;
import com.farmabook.farmAbook.tractor.enums.TractorScheduleStatus;

public interface TractorScheduleService {

    void createSchedule(UUID userId, CreateScheduleRequest request);

    List<TractorScheduleResponse> getSchedulesByFarmer(UUID userId, Long farmerId);

    List<TractorScheduleResponse> getSchedulesByFarmer(UUID userId, Long farmerId, TractorScheduleStatus status);
    TractorScheduleResponse updateScheduleStatus(UUID userId, Long scheduleId, TractorScheduleStatus newStatus);


}
