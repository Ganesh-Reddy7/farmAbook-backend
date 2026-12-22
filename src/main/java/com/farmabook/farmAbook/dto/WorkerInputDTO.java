package com.farmabook.farmAbook.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class WorkerInputDTO {
    private String name;
    private String role;
    private Double wage;
}