package com.farmabook.farmAbook.cultivation.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class WorkerDTO {
    private UUID investmentId;
    private UUID workerId;
    private String name;
    private String role;
    private Double wage;
    private boolean paymentDone;
}