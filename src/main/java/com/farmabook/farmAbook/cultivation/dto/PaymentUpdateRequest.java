package com.farmabook.farmAbook.cultivation.dto;

import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
public class PaymentUpdateRequest {
    private List<UUID> workerIds;
    private boolean paymentDone;

    // getters & setters
    public List<UUID> getWorkerIds() { return workerIds; }
    public void setWorkerIds(List<UUID> workerIds) { this.workerIds = workerIds; }
    public boolean isPaymentDone() { return paymentDone; }
    public void setPaymentDone(boolean paymentDone) { this.paymentDone = paymentDone; }
}
