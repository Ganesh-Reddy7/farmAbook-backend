package com.farmabook.farmAbook.cultivation.dto;

import com.farmabook.farmAbook.cultivation.enums.Season;

import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class InvestmentDTO {
    private UUID investmentId;
    private Double amount;
    private Double remainingAmount;
    private String description;
    private String date;
    private UUID cycleId;
    private String cropName;
    private String cropDisplayName;
    private Integer year;
    private  Season season;
    private UUID bookingId; // null unless it is the cost of a booked service
    private UUID dealId; // null unless it is a rent paid in Rent & Buy
    private UUID storageBookingId; // null unless it is the cost of a storage
    private UUID shopOrderId; // null unless it was bought in a shop
    private UUID livestockRequestId; // null unless it is an animal bought in Livestock
}