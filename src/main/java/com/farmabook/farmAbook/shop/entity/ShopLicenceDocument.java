package com.farmabook.farmAbook.shop.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** Photo of a licence. Deleted as soon as an admin has decided. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "shop_licence_documents")
public class ShopLicenceDocument {

    @Id
    private UUID licenceId;

    @Column(nullable = false)
    private byte[] image;
}
