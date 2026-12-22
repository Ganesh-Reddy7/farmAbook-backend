package com.farmabook.farmAbook.farmer.entity;

import com.farmabook.farmAbook.catalog.location.entity.District;
import com.farmabook.farmAbook.catalog.location.entity.State;
import com.farmabook.farmAbook.catalog.location.entity.SubDistrict;
import com.farmabook.farmAbook.catalog.location.entity.Village;
import com.farmabook.farmAbook.cultivation.entity.Investment;
import com.farmabook.farmAbook.farmer.enums.Gender;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.land.entity.Parcel;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Data
@Table(name = "farmer")
public class Farmer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @UuidGenerator
    @Column(name = "farmer_id", updatable = false, nullable = false, unique = true)
    private UUID farmerId;

    private String name;

    private String phoneNumber;

    private LocalDate dateOfBirth;
    private String location;
    @Enumerated(EnumType.STRING)
    @Column(name = "gender", length = 20)
    private Gender gender;

    @Column(unique = true, length = 12)
    private String aadhaarNumber;

    @Column(nullable = false)
    private Integer profileSetupPercentage = 0;

    @Column(name = "is_profile_complete", nullable = false)
    private Boolean isProfileComplete = false;

    private Double farmSizeAcres;

    // Location hierarchy — proper relations instead of raw UUIDs
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "state_id", referencedColumnName = "id")
    private State state;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "district_id", referencedColumnName = "id")
    private District district;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sub_district_id", referencedColumnName = "id")
    private SubDistrict subDistrict;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "village_id", referencedColumnName = "id")
    private Village village;

    private String pincode;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "user_id", nullable = false, unique = true)
    private User user;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "farmer", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Parcel> parcels = new ArrayList<>();

    @OneToMany(mappedBy = "farmer", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Investment> investments = new ArrayList<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}