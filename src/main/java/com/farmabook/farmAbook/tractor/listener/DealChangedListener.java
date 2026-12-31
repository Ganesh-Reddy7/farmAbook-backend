package com.farmabook.farmAbook.tractor.listener;

import com.farmabook.farmAbook.exchange.event.DealChangedEvent;
import com.farmabook.farmAbook.tractor.service.MachineOfferService;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Keeps the tractors, equipment and returns the same as the deals about them. */
@Component
public class DealChangedListener {

    private final MachineOfferService machineOfferService;

    public DealChangedListener(MachineOfferService machineOfferService) {
        this.machineOfferService = machineOfferService;
    }

    // Synchronous on purpose: the deal and what follows change together or not at all
    @EventListener
    public void onDealChanged(DealChangedEvent event) {
        machineOfferService.follow(event.deal(), event.type());
    }
}
