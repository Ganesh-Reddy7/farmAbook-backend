package com.farmabook.farmAbook.mandi.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** A commodity the user wants to see first. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@IdClass(MandiFollow.Key.class)
@Table(name = "mandi_follows")
public class MandiFollow {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Id
    @Column(name = "commodity_id")
    private UUID commodityId;

    public record Key(UUID userId, UUID commodityId) implements java.io.Serializable {
    }
}
