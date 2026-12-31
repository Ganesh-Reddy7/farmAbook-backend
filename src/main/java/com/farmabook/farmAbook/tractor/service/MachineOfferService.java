package com.farmabook.farmAbook.tractor.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.exchange.entity.ExchangeDeal;
import com.farmabook.farmAbook.exchange.enums.DealStatus;
import com.farmabook.farmAbook.exchange.enums.ExchangeEventType;
import com.farmabook.farmAbook.exchange.repository.ExchangeDealRepository;
import com.farmabook.farmAbook.exchange.service.ItemService;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.tractor.dto.MachineOfferDTO;
import com.farmabook.farmAbook.tractor.dto.MachineOfferRequestDTO;
import com.farmabook.farmAbook.tractor.dto.MachineRentDTO;
import com.farmabook.farmAbook.tractor.entity.MachineOffer;
import com.farmabook.farmAbook.tractor.entity.Tractor;
import com.farmabook.farmAbook.tractor.entity.TractorActivity;
import com.farmabook.farmAbook.tractor.repository.MachineOfferRepository;
import com.farmabook.farmAbook.tractor.repository.TractorActivityRepository;
import com.farmabook.farmAbook.tractor.repository.TractorEquipmentRepository;
import com.farmabook.farmAbook.tractor.repository.TractorRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tractors and equipment that their owner rents out or sells in Rent & Buy. */
@Service
public class MachineOfferService {

    private final MachineOfferRepository offerRepository;
    private final TractorRepository tractorRepository;
    private final TractorEquipmentRepository equipmentRepository;
    private final TractorActivityRepository activityRepository;
    private final ExchangeDealRepository dealRepository;
    private final TractorEquipmentService equipmentService;
    private final FarmerAccessService farmerAccessService;
    private final ItemService itemService;

    public MachineOfferService(MachineOfferRepository offerRepository, TractorRepository tractorRepository,
                               TractorEquipmentRepository equipmentRepository,
                               TractorActivityRepository activityRepository, ExchangeDealRepository dealRepository,
                               TractorEquipmentService equipmentService, FarmerAccessService farmerAccessService,
                               ItemService itemService) {
        this.offerRepository = offerRepository;
        this.tractorRepository = tractorRepository;
        this.equipmentRepository = equipmentRepository;
        this.activityRepository = activityRepository;
        this.dealRepository = dealRepository;
        this.equipmentService = equipmentService;
        this.farmerAccessService = farmerAccessService;
        this.itemService = itemService;
    }

    /** Answers with the id of the new item, which is then changed like every other one. */
    @Transactional
    public UUID offer(UUID userId, MachineOfferRequestDTO dto) {
        if ((dto.tractorId() == null) == (dto.equipmentId() == null)) {
            throw new BusinessRuleException("Choose a tractor or equipment");
        }
        if (dto.tractorId() != null) {
            Tractor tractor = tractorRepository.findById(dto.tractorId())
                    .orElseThrow(() -> new ResourceNotFoundException("Tractor not found"));
            farmerAccessService.requireOwnFarmer(userId, tractor.getFarmer().getId());
        }
        equipmentService.findUsable(userId, dto.equipmentId());
        if (dto.item().quantity() != 1) throw new BusinessRuleException("Only this one machine can be offered here");
        boolean offered = offerRepository.findOpen(userId).stream().anyMatch(o -> dto.tractorId() != null
                ? dto.tractorId().equals(o.getTractorId()) : dto.equipmentId().equals(o.getEquipmentId()));
        if (offered) throw new BusinessRuleException("You already offer this machine");
        UUID itemId = itemService.create(userId, dto.item());
        offerRepository.save(new MachineOffer(itemId, dto.tractorId(), dto.equipmentId()));
        return itemId;
    }

    @Transactional(readOnly = true)
    public List<MachineOfferDTO> getOpen(UUID userId) {
        return offerRepository.findOpen(userId).stream()
                .map(o -> new MachineOfferDTO(o.getItemId(), o.getTractorId(), o.getEquipmentId())).toList();
    }

    /** Null unless the user rented out a tractor or equipment in this deal and it came back. */
    @Transactional(readOnly = true)
    public MachineRentDTO getRent(UUID userId, UUID dealId) {
        return findRent(userId, dealId).map(o -> new MachineRentDTO(o.getTractorId(), o.getEquipmentId(),
                activityRepository.findByDealId(dealId).isPresent())).orElse(null);
    }

    /** Marks a new return as the rent of a deal, which counts once. What was paid there is paid here too. */
    void link(TractorActivity activity, UUID userId, UUID dealId) {
        if (dealId == null) return;
        findRent(userId, dealId).orElseThrow(() -> new ResourceNotFoundException("Deal not found"));
        if (activityRepository.findByDealId(dealId).isPresent()) {
            throw new BusinessRuleException("This rent is already in your returns");
        }
        activity.setDealId(dealId);
        if (dealRepository.getReferenceById(dealId).getPaidAt() != null) activity.setAmountPaid(activity.getAmountEarned());
    }

    private Optional<MachineOffer> findRent(UUID userId, UUID dealId) {
        return dealRepository.findById(dealId)
                .filter(d -> d.isRent() && d.getStatus() == DealStatus.COMPLETED && d.getItem().getOwnerId().equals(userId))
                .flatMap(d -> offerRepository.findById(d.getItem().getId()));
    }

    /** Must run in the transaction of the deal. */
    public void follow(ExchangeDeal deal, ExchangeEventType step) {
        if (step == ExchangeEventType.PAID) {
            activityRepository.findByDealId(deal.getId())
                    .ifPresent(activity -> activity.setAmountPaid(activity.getAmountEarned()));
        }
        if (step == ExchangeEventType.SOLD) offerRepository.findById(deal.getItem().getId()).ifPresent(this::retire);
    }

    /** A sold machine can no longer be planned or booked. Its returns and expenses stay. */
    private void retire(MachineOffer offer) {
        if (offer.getTractorId() != null) {
            tractorRepository.findById(offer.getTractorId()).ifPresent(t -> t.setStatus("Inactive"));
        } else {
            equipmentRepository.findById(offer.getEquipmentId()).ifPresent(e -> e.setIsActive(false));
        }
    }
}
