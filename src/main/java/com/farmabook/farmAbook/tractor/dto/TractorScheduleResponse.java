package com.farmabook.farmAbook.tractor.dto;

import com.farmabook.farmAbook.tractor.enums.AreaUnit;
import com.farmabook.farmAbook.tractor.enums.EquipmentType;
import com.farmabook.farmAbook.tractor.enums.TractorScheduleStatus;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TractorScheduleResponse {

    private Long id;
    private Long tractorId;
    private UUID equipmentId;
    private EquipmentType equipmentType;
    private String equipmentName;
    private Long farmerId;
    private Long clientId;
    private String jobType;
    private LocalDateTime scheduleDateTime;
    private TractorScheduleStatus status;
    private Integer priorityOrder;
    private String clientDisplayName;
    private BigDecimal area;
    private AreaUnit areaUnit;
    private BigDecimal areaInAcres;
    private BigDecimal expectedJobCost;
    private BigDecimal expectedFuelLitres;
    private BigDecimal expectedFuelCost;

    /** Seconds worked so far, without breaks; only set while the job is IN_PROGRESS or PAUSED. */
    private Long elapsedSeconds;

    /** Set when the job comes from a booked service. It is then finished and cancelled there. */
    private UUID bookingId;

}
