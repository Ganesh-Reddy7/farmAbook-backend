package com.farmabook.farmAbook.cultivation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
public class InvestmentCreateRequestDTO {
    @NotNull(message = "Crop cycle is required")
    private UUID cycleId;

    private String description;
    private String date; // yyyy-MM-dd
    private boolean paid; // optional, false when left out
    private UUID bookingId; // the finished service booking it is the cost of, optional
    private UUID dealId; // the finished rent of Rent & Buy it is the cost of, optional
}