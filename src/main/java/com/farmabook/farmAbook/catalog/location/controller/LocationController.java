package com.farmabook.farmAbook.catalog.location.controller;

import com.farmabook.farmAbook.catalog.location.dto.LocationOptionDTO;
import com.farmabook.farmAbook.catalog.location.service.LocationService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/locations")
public class LocationController {

    @Autowired
    private LocationService locationService;

    @GetMapping("/states")
    public ResponseEntity<List<LocationOptionDTO>> getStates() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(24, TimeUnit.HOURS).cachePublic())
                .body(locationService.getAllStates());
    }

    @GetMapping("/districts")
    public ResponseEntity<List<LocationOptionDTO>> getDistricts(@RequestParam UUID stateId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(24, TimeUnit.HOURS).cachePublic())
                .body(locationService.getDistrictsByState(stateId));
    }

    @GetMapping("/sub-districts")
    public ResponseEntity<List<LocationOptionDTO>> getSubDistricts(@RequestParam UUID districtId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(24, TimeUnit.HOURS).cachePublic())
                .body(locationService.getSubDistrictsByDistrict(districtId));
    }

    @GetMapping("/villages")
    public ResponseEntity<List<LocationOptionDTO>> getVillages(
            @RequestParam UUID subDistrictId,
            @RequestParam(required = false) String search) {

        var response = ResponseEntity.ok();
        // Don't tell the client to cache search results — same reasoning as skipping @Cacheable for search
        if (search == null || search.isBlank()) {
            response = (ResponseEntity.BodyBuilder) response.cacheControl(
                    CacheControl.maxAge(24, TimeUnit.HOURS).cachePublic());
        }
        return response.body(locationService.getVillagesBySubDistrict(subDistrictId, search));
    }

    @PostMapping("/admin/locations/refresh-cache")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> refreshLocationCache() {
        locationService.evictAllLocationCaches();
        return ResponseEntity.noContent().build();
    }
}