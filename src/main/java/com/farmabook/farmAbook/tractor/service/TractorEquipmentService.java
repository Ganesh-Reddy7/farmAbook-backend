package com.farmabook.farmAbook.tractor.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.tractor.dto.EquipmentDTO;
import com.farmabook.farmAbook.tractor.dto.EquipmentRequestDTO;
import com.farmabook.farmAbook.tractor.entity.TractorEquipment;
import com.farmabook.farmAbook.tractor.enums.EquipmentType;
import com.farmabook.farmAbook.tractor.repository.TractorEquipmentRepository;
import com.farmabook.farmAbook.tractor.repository.TractorEquipmentRepository.Cost;
import com.farmabook.farmAbook.tractor.repository.TractorEquipmentRepository.Work;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TractorEquipmentService {

    private final TractorEquipmentRepository equipmentRepository;
    private final FarmerAccessService farmerAccessService;

    public TractorEquipmentService(TractorEquipmentRepository equipmentRepository,
                                   FarmerAccessService farmerAccessService) {
        this.equipmentRepository = equipmentRepository;
        this.farmerAccessService = farmerAccessService;
    }

    @Transactional(readOnly = true)
    public List<EquipmentDTO> getMine(UUID userId) {
        Long farmerId = farmerAccessService.requireFarmer(userId).getId();
        Map<UUID, Work> work = equipmentRepository.sumWork(farmerId).stream()
                .collect(Collectors.toMap(Work::getEquipmentId, Function.identity()));
        Map<UUID, Double> costs = equipmentRepository.sumCosts(farmerId).stream()
                .collect(Collectors.toMap(Cost::getEquipmentId, Cost::getCost));
        return equipmentRepository.findByFarmer_IdAndIsActiveTrueOrderByCreatedAt(farmerId).stream()
                .map(e -> toDTO(e, work.get(e.getId()), costs.getOrDefault(e.getId(), 0.0)))
                .toList();
    }

    @Transactional
    public UUID add(UUID userId, EquipmentRequestDTO dto) {
        Farmer farmer = farmerAccessService.requireFarmer(userId);
        TractorEquipment equipment = new TractorEquipment();
        equipment.setFarmer(farmer);
        fill(equipment, dto);
        return equipmentRepository.save(equipment).getId();
    }

    @Transactional
    public void update(UUID userId, UUID id, EquipmentRequestDTO dto) {
        fill(requireUsable(userId, id), dto);
    }

    /** Hides it. Its returns and expenses keep it. */
    @Transactional
    public void remove(UUID userId, UUID id) {
        requireOwn(userId, id).setIsActive(false);
    }

    /** The user's own equipment that was not removed, for a new return, expense or job. Null without an id. */
    public TractorEquipment findUsable(UUID userId, UUID id) {
        return id == null ? null : requireUsable(userId, id);
    }

    private TractorEquipment requireUsable(UUID userId, UUID id) {
        TractorEquipment equipment = requireOwn(userId, id);
        if (!equipment.getIsActive()) {
            throw new BusinessRuleException("This equipment was removed");
        }
        return equipment;
    }

    private TractorEquipment requireOwn(UUID userId, UUID id) {
        TractorEquipment equipment = equipmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Equipment not found with id " + id));
        farmerAccessService.requireOwnFarmer(userId, equipment.getFarmer().getId());
        return equipment;
    }

    private static void fill(TractorEquipment equipment, EquipmentRequestDTO dto) {
        String name = dto.name() == null || dto.name().isBlank() ? null : dto.name().trim();
        if (dto.type() == EquipmentType.OTHER && name == null) {
            throw new BusinessRuleException("Name is required for other equipment");
        }
        equipment.setType(dto.type());
        equipment.setName(name);
        equipment.setPurchaseDate(dto.purchaseDate());
        equipment.setPurchaseCost(dto.purchaseCost());
    }

    private static EquipmentDTO toDTO(TractorEquipment e, Work work, double cost) {
        double returns = work == null ? 0 : work.getReturns();
        double received = work == null ? 0 : work.getReceived();
        return new EquipmentDTO(e.getId(), e.getType(), e.getName(), e.getPurchaseDate(), e.getPurchaseCost(),
                work == null ? 0 : work.getJobs(), work == null ? 0 : work.getRentals(),
                rounded(work == null ? 0 : work.getAcres()), rounded(returns), rounded(received),
                rounded(returns - received), rounded(cost),
                work == null ? 0 : work.getFuelJobs(), work == null ? BigDecimal.ZERO : work.getFuelCost());
    }

    // Returns and expenses are stored as doubles
    private static BigDecimal rounded(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
