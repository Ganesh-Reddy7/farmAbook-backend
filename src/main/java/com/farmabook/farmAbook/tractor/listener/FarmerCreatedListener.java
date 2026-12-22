package com.farmabook.farmAbook.tractor.listener;

import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.event.FarmerCreatedEvent;
import com.farmabook.farmAbook.tractor.service.TractorClientService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Gives every new farmer the default SELF and OTHERS tractor clients. */
@Component
public class FarmerCreatedListener {

    private final TractorClientService tractorClientService;

    public FarmerCreatedListener(TractorClientService tractorClientService) {
        this.tractorClientService = tractorClientService;
    }

    // Synchronous on purpose: runs in the publisher's transaction, so a failure rolls back the farmer too
    @EventListener
    public void onFarmerCreated(FarmerCreatedEvent event) {
        Farmer farmer = event.farmer();
        tractorClientService.ensureSystemClients(farmer, farmer.getUser());
    }
}
