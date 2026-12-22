package com.farmabook.farmAbook.cultivation.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class WorkerInputDTO {
    private String name;
    private String role;
    private Double wage;
}