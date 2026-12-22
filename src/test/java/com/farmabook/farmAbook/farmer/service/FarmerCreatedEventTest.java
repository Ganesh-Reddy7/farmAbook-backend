package com.farmabook.farmAbook.farmer.service;

import com.farmabook.farmAbook.catalog.location.repository.VillageRepository;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.land.repository.ParcelRepository;
import com.farmabook.farmAbook.tractor.listener.FarmerCreatedListener;
import com.farmabook.farmAbook.tractor.service.TractorClientService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Uses a real Spring context so the event really travels from FarmerService to the tractor module. */
@SpringJUnitConfig({FarmerService.class, FarmerCreatedListener.class})
class FarmerCreatedEventTest {

    @Autowired private FarmerService farmerService;
    @MockitoBean private FarmerRepository farmerRepository;
    @MockitoBean private FarmerProfileCalculator profileCalculator;
    @MockitoBean private VillageRepository villageRepository;
    @MockitoBean private ParcelRepository parcelRepository;
    @MockitoBean private TractorClientService tractorClientService;

    @Test
    void newFarmerGetsDefaultTractorClients() {
        User user = new User();
        Farmer saved = new Farmer();
        saved.setUser(user);
        when(farmerRepository.save(any())).thenReturn(saved);

        farmerService.createInitialFarmerProfile(user);

        verify(tractorClientService).ensureSystemClients(saved, user);
    }

    @Test
    void failureInTractorModuleReachesTheCaller() {
        when(farmerRepository.save(any())).thenReturn(new Farmer());
        doThrow(new IllegalStateException("boom")).when(tractorClientService).ensureSystemClients(any(), any());

        assertThatThrownBy(() -> farmerService.createInitialFarmerProfile(new User()))
                .isInstanceOf(IllegalStateException.class);
    }
}
