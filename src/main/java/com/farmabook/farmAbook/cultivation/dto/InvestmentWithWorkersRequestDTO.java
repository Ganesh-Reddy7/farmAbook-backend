package com.farmabook.farmAbook.cultivation.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
public class InvestmentWithWorkersRequestDTO {
    @NotNull(message = "Crop cycle is required")
    private UUID cycleId;

    private String description;
    private String date;

    @NotEmpty(message = "At least one worker is required")
    private List<WorkerInputDTO> workers;
}