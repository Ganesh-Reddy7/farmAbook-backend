package com.farmabook.farmAbook.cultivation.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Entity
public class Worker {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String role;

    private Double wage;

    private boolean paymentDone;
    @UuidGenerator
    @Column(name = "worker_id", updatable = false, nullable = false, unique = true)
    private UUID workerId;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "investment_id", referencedColumnName = "investment_id")
    private Investment investment;

    // Getters & Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public Double getWage() { return wage; }
    public void setWage(Double wage) { this.wage = wage; }

    public boolean isPaymentDone() { return paymentDone; } // ✅ getter
    public void setPaymentDone(boolean paymentDone) { this.paymentDone = paymentDone; } // ✅ setter

    public Investment getInvestment() { return investment; }
    public void setInvestment(Investment investment) { this.investment = investment; }

    public Boolean getPaymentDone() { return paymentDone; }
//    public void setPaymentDone(Boolean paymentDone) { this.paymentDone = paymentDone; }
}
