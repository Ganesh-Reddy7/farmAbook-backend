package com.farmabook.farmAbook.booking.service;

import com.farmabook.farmAbook.booking.dto.ServiceTypeDTO;
import com.farmabook.farmAbook.booking.dto.ServiceWorkDTO;
import com.farmabook.farmAbook.booking.dto.TimeDTO;
import com.farmabook.farmAbook.booking.dto.WorkPriceDTO;
import com.farmabook.farmAbook.booking.entity.ServiceOffering;
import com.farmabook.farmAbook.booking.entity.ServiceType;
import com.farmabook.farmAbook.booking.entity.ServiceWork;
import com.farmabook.farmAbook.booking.entity.WorkPrice;
import com.farmabook.farmAbook.booking.repository.ServiceTypeRepository;
import com.farmabook.farmAbook.booking.repository.ServiceWorkRepository;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The services and works that exist. New ones are only rows in the database. */
@Service
public class ServiceCatalog {

    private final ServiceTypeRepository typeRepository;
    private final ServiceWorkRepository workRepository;

    public ServiceCatalog(ServiceTypeRepository typeRepository, ServiceWorkRepository workRepository) {
        this.typeRepository = typeRepository;
        this.workRepository = workRepository;
    }

    @Transactional(readOnly = true)
    public List<ServiceTypeDTO> getTypes() {
        List<ServiceWork> works = workRepository.findByIsActiveTrueOrderByPosition();
        return typeRepository.findByIsActiveTrueOrderByPosition().stream()
                .map(type -> new ServiceTypeDTO(type.getCode(), type.getName().text(), type.getAbout().text(),
                        type.getLicence().text(), times(type.getDefaultSlots()),
                        works.stream().filter(w -> w.getTypeCode().equals(type.getCode())).map(ServiceWorkDTO::of).toList()))
                .toList();
    }

    ServiceType requireType(String code) {
        return typeRepository.findById(code).filter(ServiceType::getIsActive)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found"));
    }

    /** By code, in the order they are shown. */
    Map<String, ServiceWork> works() {
        return workRepository.findByIsActiveTrueOrderByPosition().stream()
                .collect(Collectors.toMap(ServiceWork::getCode, Function.identity(), (a, b) -> a, java.util.LinkedHashMap::new));
    }

    /** Works that are not offered any more in the app are left out. */
    static List<WorkPriceDTO> pricesOf(ServiceOffering offering, Map<String, ServiceWork> works) {
        return works.values().stream()
                .filter(work -> offering.getPrices().containsKey(work.getCode()))
                .map(work -> {
                    WorkPrice p = offering.getPrices().get(work.getCode());
                    return new WorkPriceDTO(work.getCode(), work.getName().text(), work.getUnit(), p.price(),
                            p.minQuantity(), p.maxQuantity(), p.minCharge(), p.maxLoad());
                }).toList();
    }

    static List<TimeDTO> times(String slots) {
        return Arrays.stream(slots.split(",")).map(slot -> {
            String[] ends = slot.trim().split("-");
            return new TimeDTO(LocalTime.parse(ends[0]), LocalTime.parse(ends[1]));
        }).toList();
    }
}
