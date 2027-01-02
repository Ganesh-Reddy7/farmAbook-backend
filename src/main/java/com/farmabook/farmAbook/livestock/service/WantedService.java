package com.farmabook.farmAbook.livestock.service;

import com.farmabook.farmAbook.catalog.location.service.PincodeService;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.livestock.dto.ReportRequestDTO;
import com.farmabook.farmAbook.livestock.dto.WantedDTO;
import com.farmabook.farmAbook.livestock.dto.WantedRequestDTO;
import com.farmabook.farmAbook.livestock.entity.LivestockKind;
import com.farmabook.farmAbook.livestock.entity.LivestockReport;
import com.farmabook.farmAbook.livestock.entity.LivestockWanted;
import com.farmabook.farmAbook.livestock.enums.ListingStatus;
import com.farmabook.farmAbook.livestock.enums.Sex;
import com.farmabook.farmAbook.livestock.repository.LivestockReportRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockWantedRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** What people want to buy. Sellers near by answer with one of their animals. */
@Service
public class WantedService {

    private static final int PAGE = 20;
    private static final int MOST_POSTS = 10;

    private final LivestockWantedRepository wantedRepository;
    private final LivestockReportRepository reportRepository;
    private final LivestockLock lock;
    private final ListingRules rules;
    private final PincodeService pincodeService;

    public WantedService(LivestockWantedRepository wantedRepository, LivestockReportRepository reportRepository,
                         LivestockLock lock, ListingRules rules, PincodeService pincodeService) {
        this.wantedRepository = wantedRepository;
        this.reportRepository = reportRepository;
        this.lock = lock;
        this.rules = rules;
        this.pincodeService = pincodeService;
    }

    /** What others want within so many kilometres, the nearest first. */
    @Transactional
    public PageDTO<WantedDTO> search(UUID userId, String pincode, int radius, String kind, int page) {
        pincodeService.require(pincode);
        Map<UUID, Double> distances = ListingRules.distances(
                wantedRepository.findNearby(userId, pincode, radius, kind, IndiaTime.today()));
        List<UUID> order = new ArrayList<>(distances.keySet());
        int from = (int) Math.min((long) Math.max(page, 0) * PAGE, order.size());
        int to = Math.min(from + PAGE, order.size());
        Map<UUID, LivestockWanted> found = wantedRepository.findByIdIn(order.subList(from, to)).stream()
                .collect(Collectors.toMap(LivestockWanted::getId, Function.identity()));
        return new PageDTO<>(order.subList(from, to).stream().map(id -> LivestockMapper.toDTO(
                found.get(id), userId, (int) Math.round(distances.get(id)))).toList(), to < order.size());
    }

    @Transactional(readOnly = true)
    public PageDTO<WantedDTO> getMine(UUID userId, List<ListingStatus> status, int page) {
        List<ListingStatus> wanted = status == null || status.isEmpty() ? List.of(ListingStatus.values()) : status;
        return PageDTO.of(wantedRepository.findByOwnerIdAndStatusIn(userId, wanted,
                        PageRequest.of(page, PAGE, Sort.by(Sort.Direction.DESC, "createdAt"))),
                w -> LivestockMapper.toDTO(w, userId, null));
    }

    /** @param pincode where the user is, for the distance, optional */
    @Transactional
    public WantedDTO getOne(UUID userId, UUID wantedId, String pincode) {
        LivestockWanted wanted = requireVisible(userId, wantedId);
        return LivestockMapper.toDTO(wanted, userId, pincodeService.find(pincode)
                .map(p -> (int) Math.round(p.distanceTo(wanted.getPincode()))).orElse(null));
    }

    /** Answers with the id of the new post. */
    @Transactional
    public UUID create(UUID userId, WantedRequestDTO dto) {
        if (wantedRepository.countByOwnerIdAndStatusIn(userId, ListingStatus.OPEN) >= MOST_POSTS) {
            throw new BusinessRuleException("You already have too many listings");
        }
        LivestockWanted wanted = new LivestockWanted();
        rules.begin(wanted, userId);
        apply(wanted, dto);
        return wantedRepository.save(wanted).getId();
    }

    @Transactional
    public void update(UUID userId, UUID wantedId, WantedRequestDTO dto) {
        LivestockWanted wanted = lockOwn(userId, wantedId);
        ListingRules.requireOpen(wanted);
        apply(wanted, dto);
    }

    private void apply(LivestockWanted w, WantedRequestDTO dto) {
        rules.apply(w, dto.kindCode(), dto.breedCode(), dto.quantity(), dto.pincode());
        LivestockKind kind = w.getKind();
        w.setSex(kind.getFixedSex() != null || dto.sex() == Sex.MIXED ? null : dto.sex());
        w.setMaxPrice(dto.maxPrice());
        w.setMinMilk(kind.getGivesMilk() && w.getSex() != Sex.MALE ? dto.minMilk() : null);
        w.setRadiusKm(dto.radiusKm());
        w.setNote(ListingRules.trimmed(dto.note()));
    }

    @Transactional
    public void setStatus(UUID userId, UUID wantedId, ListingStatus status) {
        rules.setStatus(lockOwn(userId, wantedId), status);
    }

    @Transactional
    public void renew(UUID userId, UUID wantedId) {
        rules.renew(lockOwn(userId, wantedId));
    }

    @Transactional
    public void report(UUID userId, UUID wantedId, ReportRequestDTO dto) {
        LivestockWanted wanted = requireVisible(userId, wantedId);
        if (wanted.getOwnerId().equals(userId)) throw new BusinessRuleException("You cannot report your own listing");
        if (reportRepository.existsByWantedIdAndReporterId(wantedId, userId)) {
            throw new BusinessRuleException("You already reported this listing");
        }
        LivestockReport report = new LivestockReport();
        report.setWantedId(wantedId);
        report.setReporterId(userId);
        report.setReason(dto.reason());
        report.setNote(ListingRules.trimmed(dto.note()));
        reportRepository.save(report);
    }

    private LivestockWanted requireVisible(UUID userId, UUID wantedId) {
        return wantedRepository.findById(wantedId)
                .filter(w -> ListingRules.isShown(w) || w.getOwnerId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Wanted post not found"));
    }

    private LivestockWanted lockOwn(UUID userId, UUID wantedId) {
        LivestockWanted wanted = lock.wanted(wantedId);
        if (!wanted.getOwnerId().equals(userId)) throw new ResourceNotFoundException("Wanted post not found");
        return wanted;
    }
}
