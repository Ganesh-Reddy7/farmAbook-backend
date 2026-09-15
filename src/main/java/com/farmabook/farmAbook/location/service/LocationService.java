package com.farmabook.farmAbook.location.service;

import com.farmabook.farmAbook.location.dto.LocationOptionDTO;
import com.farmabook.farmAbook.entity.*;
import com.farmabook.farmAbook.location.entity.Village;
import com.farmabook.farmAbook.location.repository.DistrictRepository;
import com.farmabook.farmAbook.location.repository.StateRepository;
import com.farmabook.farmAbook.location.repository.SubDistrictRepository;
import com.farmabook.farmAbook.location.repository.VillageRepository;
import com.farmabook.farmAbook.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class LocationService {

    @Autowired private StateRepository stateRepository;
    @Autowired private DistrictRepository districtRepository;
    @Autowired private SubDistrictRepository subDistrictRepository;
    @Autowired private VillageRepository villageRepository;

    @Cacheable("states")
    public List<LocationOptionDTO> getAllStates() {
        return stateRepository.findAll().stream()
                .map(s -> new LocationOptionDTO(s.getId(), s.getNameEn(), s.getStateCode()))
                .sorted((a, b) -> a.getNameEn().compareTo(b.getNameEn()))
                .collect(Collectors.toList());
    }
    @Cacheable(value = "districts", key = "#stateId")
    public List<LocationOptionDTO> getDistrictsByState(UUID stateId) {
        return districtRepository.findByState_IdOrderByNameEnAsc(stateId).stream()
                .map(d -> new LocationOptionDTO(d.getId(), d.getNameEn(), d.getDistrictCode()))
                .collect(Collectors.toList());
    }
    @Cacheable(value = "subDistricts", key = "#districtId")
    public List<LocationOptionDTO> getSubDistrictsByDistrict(UUID districtId) {
        return subDistrictRepository.findByDistrict_IdOrderByNameEnAsc(districtId).stream()
                .map(sd -> new LocationOptionDTO(sd.getId(), sd.getNameEn(), sd.getSubDistrictCode()))
                .collect(Collectors.toList());
    }
    @Cacheable(value = "villages", condition = "#search == null || #search.isBlank()", key = "#subDistrictId")
    public List<LocationOptionDTO> getVillagesBySubDistrict(UUID subDistrictId, String search) {
        List<Village> villages = (search != null && !search.isBlank())
                ? villageRepository.searchInSubDistrict(subDistrictId, search)
                : villageRepository.findBySubDistrict_IdOrderByNameEnAsc(subDistrictId);

        return villages.stream()
                .map(v -> new LocationOptionDTO(v.getId(), v.getNameEn(), v.getVillageCode()))
                .collect(Collectors.toList());
    }
    @CacheEvict(value = {"states", "districts", "subDistricts", "villages"}, allEntries = true)
    public void evictAllLocationCaches() {
        // body intentionally empty — annotation does the work
    }
}
