package com.farmabook.farmAbook.tractor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** Which tractor or equipment an item of Rent & Buy is, always one of the two. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "tractor_offers")
public class MachineOffer {

    @Id
    @Column(name = "item_id")
    private UUID itemId;

    @Column(name = "tractor_id", updatable = false)
    private Long tractorId;

    @Column(name = "equipment_id", updatable = false)
    private UUID equipmentId;

    public MachineOffer(UUID itemId, Long tractorId, UUID equipmentId) {
        this.itemId = itemId;
        this.tractorId = tractorId;
        this.equipmentId = equipmentId;
    }
}
