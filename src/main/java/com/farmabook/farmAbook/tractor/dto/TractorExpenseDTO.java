package com.farmabook.farmAbook.tractor.dto;

import com.farmabook.farmAbook.tractor.entity.TractorEquipment;
import com.farmabook.farmAbook.tractor.enums.EquipmentType;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.LocalDate;
import java.util.UUID;

public class TractorExpenseDTO {
    private Long id;
    private Long tractorId;
    private UUID equipmentId; // the tractor, the equipment or both
    private EquipmentType equipmentType; // only sent
    private String equipmentName; // only sent
    private LocalDate expenseDate;
    private String type;
    private Double litres;
    private Double cost;
    private String notes;
    private Long farmerId; // ✅ added

    public Long getFarmerId() {
        return farmerId;
    }

    public void setFarmerId(Long farmerId) {
        this.farmerId = farmerId;
    }

    // getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getTractorId() { return tractorId; }
    public void setTractorId(Long tractorId) { this.tractorId = tractorId; }

    public LocalDate getExpenseDate() { return expenseDate; }
    public void setExpenseDate(LocalDate expenseDate) { this.expenseDate = expenseDate; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public Double getLitres() { return litres; }
    public void setLitres(Double litres) { this.litres = litres; }

    public Double getCost() { return cost; }
    public void setCost(Double cost) { this.cost = cost; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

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
