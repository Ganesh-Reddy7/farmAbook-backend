package com.farmabook.farmAbook.tractor.controller;

import com.farmabook.farmAbook.tractor.dto.ClientActivitySummaryDTO;
import com.farmabook.farmAbook.tractor.dto.TractorActivityDTO;
import com.farmabook.farmAbook.tractor.dto.TractorClientDTO;
import com.farmabook.farmAbook.tractor.service.TractorActivityService;
import com.farmabook.farmAbook.tractor.service.TractorClientService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tractor-clients")
public class TractorClientController {

    private final TractorClientService clientService;
    private final TractorActivityService activityService;

    public TractorClientController(TractorClientService clientService,
                                   TractorActivityService activityService) {
        this.clientService = clientService;
        this.activityService = activityService;
    }

    @PostMapping
    public ResponseEntity<TractorClientDTO> addClient(@AuthenticationPrincipal UUID userId, @RequestBody TractorClientDTO dto) {
        return ResponseEntity.ok(clientService.addClient(userId, dto));
    }

    @GetMapping("/farmer/{farmerId}")
    public ResponseEntity<List<TractorClientDTO>> getClients(@AuthenticationPrincipal UUID userId, @PathVariable Long farmerId) {
        return ResponseEntity.ok(clientService.getClientsByFarmer(userId, farmerId));
    }

    @GetMapping("/client/{clientId}/activities")
    public ResponseEntity<ClientActivitySummaryDTO> getActivitiesByClient(@AuthenticationPrincipal UUID userId, @PathVariable Long clientId) {
        return ResponseEntity.ok(activityService.getActivitiesByClient(userId, clientId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteClient(@AuthenticationPrincipal UUID userId, @PathVariable Long id) {
        clientService.deleteClient(userId, id);
        return ResponseEntity.noContent().build();
    }
}
