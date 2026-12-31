package com.farmabook.farmAbook.tractor.dto;

import com.farmabook.farmAbook.tractor.entity.TractorEquipment;
import com.farmabook.farmAbook.tractor.enums.EquipmentType;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.time.LocalTime;

public class TractorActivityDTO {
    private Long id;
    private Long tractorId;
    private UUID equipmentId; // the tractor, the equipment or both
    private EquipmentType equipmentType; // only sent
    private String equipmentName; // only sent
    private Long farmerId;
    private LocalDate activityDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String clientName;
    private Double acresWorked;
    private Double amountEarned;
    private Double amountPaid;
    private Double amountRemaining;
    private String paymentStatus;
    private String notes;
    private Long clientId; // ✅ optional
    @DecimalMin("0.01")
    @DecimalMax("1000")
    private BigDecimal fuelLitres; // diesel the job used, optional
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal fuelCost;
    private UUID bookingId; // the booked service it comes from, optional
    private UUID dealId; // the finished deal of Rent & Buy it is the rent of, optional

    // --- Getters and Setters ---
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getTractorId() { return tractorId; }
    public void setTractorId(Long tractorId) { this.tractorId = tractorId; }

    public Long getFarmerId() { return farmerId; }
    public void setFarmerId(Long farmerId) { this.farmerId = farmerId; }

    public LocalDate getActivityDate() { return activityDate; }
    public void setActivityDate(LocalDate activityDate) { this.activityDate = activityDate; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }

    public String getClientName() { return clientName; }
    public void setClientName(String clientName) { this.clientName = clientName; }

    public Double getAcresWorked() { return acresWorked; }
    public void setAcresWorked(Double acresWorked) { this.acresWorked = acresWorked; }

    public Double getAmountEarned() { return amountEarned; }
    public void setAmountEarned(Double amountEarned) { this.amountEarned = amountEarned; }

    public Double getAmountPaid() { return amountPaid; }
    public void setAmountPaid(Double amountPaid) { this.amountPaid = amountPaid; }

    public Double getAmountRemaining() { return amountRemaining; }
    public void setAmountRemaining(Double amountRemaining) { this.amountRemaining = amountRemaining; }

    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public Long getClientId() { return clientId; }
    public void setClientId(Long clientId) { this.clientId = clientId; }

    public BigDecimal getFuelLitres() { return fuelLitres; }
    public void setFuelLitres(BigDecimal fuelLitres) { this.fuelLitres = fuelLitres; }

    public BigDecimal getFuelCost() { return fuelCost; }

    public void setFuelCost(BigDecimal fuelCost) { this.fuelCost = fuelCost; }

    public UUID getBookingId() { return bookingId; }
    public void setBookingId(UUID bookingId) { this.bookingId = bookingId; }

    public UUID getDealId() { return dealId; }
    public void setDealId(UUID dealId) { this.dealId = dealId; }

    public UUID getEquipmentId() { return equipmentId; }
    public void setEquipmentId(UUID equipmentId) { this.equipmentId = equipmentId; }

    public EquipmentType getEquipmentType() { return equipmentType; }
    public String getEquipmentName() { return equipmentName; }

    @JsonIgnore
    public void setEquipment(TractorEquipment equipment) {
        if (equipment == null) return;
        equipmentId = equipment.getId();
        equipmentType = equipment.getType();
        equipmentName = equipment.getName();
    }
}
