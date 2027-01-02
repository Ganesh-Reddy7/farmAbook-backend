package com.farmabook.farmAbook.livestock.service;

import com.farmabook.farmAbook.catalog.location.service.PincodeService;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.livestock.dto.AnimalDTO;
import com.farmabook.farmAbook.livestock.dto.AnimalDetailDTO;
import com.farmabook.farmAbook.livestock.dto.AnimalRequestDTO;
import com.farmabook.farmAbook.livestock.dto.KindDTO;
import com.farmabook.farmAbook.livestock.dto.PhotoDataDTO;
import com.farmabook.farmAbook.livestock.dto.ReportRequestDTO;
import com.farmabook.farmAbook.livestock.entity.LivestockAnimal;
import com.farmabook.farmAbook.livestock.entity.LivestockBreed;
import com.farmabook.farmAbook.livestock.entity.LivestockKind;
import com.farmabook.farmAbook.livestock.entity.LivestockPhoto;
import com.farmabook.farmAbook.livestock.entity.LivestockReport;
import com.farmabook.farmAbook.livestock.entity.LivestockRequest;
import com.farmabook.farmAbook.livestock.enums.AnimalSort;
import com.farmabook.farmAbook.livestock.enums.ListingStatus;
import com.farmabook.farmAbook.livestock.enums.PriceFor;
import com.farmabook.farmAbook.livestock.enums.RequestStatus;
import com.farmabook.farmAbook.livestock.enums.Sex;
import com.farmabook.farmAbook.livestock.repository.LivestockAnimalRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockBreedRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockKindRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockPhotoRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockReportRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockRequestRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockWantedRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Animals for sale, and how buyers find them. */
@Service
public class AnimalService {

    private static final int PAGE = 20;
    private static final int MOST_PHOTOS = 5;

    /** So that nobody fills the lists of all others. */
    private static final int MOST_ANIMALS = 50;

    private final LivestockAnimalRepository animalRepository;
    private final LivestockWantedRepository wantedRepository;
    private final LivestockKindRepository kindRepository;
    private final LivestockBreedRepository breedRepository;
    private final LivestockPhotoRepository photoRepository;
    private final LivestockRequestRepository requestRepository;
    private final LivestockReportRepository reportRepository;
    private final LivestockLock lock;
    private final LivestockMapper mapper;
    private final LivestockNotices notices;
    private final ListingRules rules;
    private final RequestService requestService;
    private final PincodeService pincodeService;
    private final RatingService ratingService;

    public AnimalService(LivestockAnimalRepository animalRepository, LivestockWantedRepository wantedRepository,
                         LivestockKindRepository kindRepository, LivestockBreedRepository breedRepository,
                         LivestockPhotoRepository photoRepository, LivestockRequestRepository requestRepository,
                         LivestockReportRepository reportRepository, LivestockLock lock, LivestockMapper mapper,
                         LivestockNotices notices, ListingRules rules, RequestService requestService,
                         PincodeService pincodeService, RatingService ratingService) {
        this.animalRepository = animalRepository;
        this.wantedRepository = wantedRepository;
        this.kindRepository = kindRepository;
        this.breedRepository = breedRepository;
        this.photoRepository = photoRepository;
        this.requestRepository = requestRepository;
        this.reportRepository = reportRepository;
        this.lock = lock;
        this.mapper = mapper;
        this.notices = notices;
        this.rules = rules;
        this.requestService = requestService;
        this.pincodeService = pincodeService;
        this.ratingService = ratingService;
    }

    @Transactional(readOnly = true)
    public List<KindDTO> getKinds() {
        Map<String, List<KindDTO.Breed>> breeds = breedRepository.findByIsActiveTrueOrderByPosition().stream()
                .collect(Collectors.groupingBy(LivestockBreed::getKindCode, Collectors.mapping(
                        b -> new KindDTO.Breed(b.getCode(), b.getName().text()), Collectors.toList())));
        return kindRepository.findByIsActiveTrueOrderByPosition().stream()
                .map(k -> new KindDTO(k.getCode(), k.getName().text(), k.getFixedSex(), k.getGivesMilk(), k.getDoesWork(),
                        k.getIsPoultry(), k.getHasTag(), k.getRearingOnly(), breeds.getOrDefault(k.getCode(), List.of())))
                .toList();
    }

    // Finding ----------------------------------------------------------------------------------

    /** Everything but the PIN code and the radius is optional. The price is for one animal. */
    public record Search(String pincode, int radius, String kind, String breed, Sex sex, BigDecimal minMilk,
                         BigDecimal maxPrice, String text, AnimalSort sort) {
    }

    /** What others sell within so many kilometres. */
    @Transactional
    public PageDTO<AnimalDTO> search(UUID userId, Search search, int page) {
        pincodeService.require(search.pincode());
        Map<UUID, Double> distances = ListingRules.distances(animalRepository.findNearby(userId, search.pincode(),
                search.radius(), search.kind(), search.breed(), search.sex() == null ? null : search.sex().name(),
                search.minMilk(), search.maxPrice(), ListingRules.trimmed(search.text()), IndiaTime.today()));
        // There are few in one region, so they are sorted here and not in the database
        List<LivestockAnimal> animals = new ArrayList<>(animalRepository.findByIdIn(distances.keySet()));
        Comparator<LivestockAnimal> nearest = Comparator
                .comparing((LivestockAnimal a) -> Math.round(distances.get(a.getId())))
                .thenComparing(LivestockAnimal::getCreatedAt, Comparator.reverseOrder())
                .thenComparing(LivestockAnimal::getId);
        animals.sort(switch (search.sort()) {
            case NEAREST -> nearest;
            case NEWEST -> Comparator.comparing(LivestockAnimal::getCreatedAt).reversed().thenComparing(nearest);
            case CHEAPEST -> Comparator.comparing(AnimalService::priceOfOne).thenComparing(nearest);
            case MOST_MILK -> Comparator.comparing(LivestockAnimal::getMilkLitres,
                    Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(nearest);
        });
        int from = (int) Math.min((long) Math.max(page, 0) * PAGE, animals.size());
        int to = Math.min(from + PAGE, animals.size());
        List<LivestockAnimal> shown = animals.subList(from, to);
        Map<UUID, UUID> photos = mapper.firstPhotos(ids(shown));
        return new PageDTO<>(shown.stream().map(a -> LivestockMapper.toDTO(
                a, (int) Math.round(distances.get(a.getId())), photos.get(a.getId()), 0)).toList(), to < animals.size());
    }

    private static BigDecimal priceOfOne(LivestockAnimal animal) {
        return animal.getPriceFor() == PriceFor.EACH ? animal.getPrice()
                : animal.getPrice().divide(BigDecimal.valueOf(Math.max(1, animal.getQuantity())), 2, RoundingMode.HALF_UP);
    }

    /** @param pincode where the user is, for the distance, optional */
    @Transactional
    public AnimalDetailDTO getDetail(UUID userId, UUID animalId, String pincode) {
        LivestockAnimal a = requireVisible(userId, animalId);
        boolean mine = a.getOwnerId().equals(userId);
        List<UUID> photos = photoRepository.findInfo(List.of(animalId)).stream()
                .map(LivestockPhotoRepository.Info::getId).toList();
        Integer distance = mine ? null : pincodeService.find(pincode)
                .map(p -> (int) Math.round(p.distanceTo(a.getPincode()))).orElse(null);
        LivestockRequest open = mine ? null : requestRepository
                .findByAnimal_IdAndBuyerIdOrderByRequestNoDesc(animalId, userId).stream()
                .filter(q -> RequestStatus.OPEN.contains(q.getStatus())).findFirst().orElse(null);
        boolean agreed = open != null && open.getStatus() == RequestStatus.ACCEPTED;
        return new AnimalDetailDTO(
                LivestockMapper.toDTO(a, distance, photos.isEmpty() ? null : photos.get(0),
                        mine ? waiting(List.of(animalId)).getOrDefault(animalId, 0L) : 0),
                mine, a.getBreed() == null ? null : a.getBreed().getCode(), a.getCalvings(), a.getIsTrained(),
                a.getWeightKg(), a.getRaisedFor(), a.getIsVaccinated(), a.getVaccinatedOn(), a.getHealthNote(),
                a.getEarTag() != null, mine || agreed ? a.getEarTag() : null, a.getDescription(),
                a.getKind().getRearingOnly(), a.getOwnerName(), ratingService.ofUser(a.getOwnerId()), photos,
                open == null ? null : open.getId(),
                mine ? a.getPincode().getPincode() : null, mine ? a.getPlace() : null, mine ? a.getStatusNote() : null);
    }

    @Transactional(readOnly = true)
    public PhotoDataDTO getPhoto(UUID userId, UUID photoId) {
        LivestockPhoto photo = photoRepository.findById(photoId)
                .orElseThrow(() -> new ResourceNotFoundException("Photo not found"));
        requireVisible(userId, photo.getAnimalId());
        return new PhotoDataDTO(Base64Image.encode(photo.getImage()));
    }

    // Selling ----------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public PageDTO<AnimalDTO> getMine(UUID userId, List<ListingStatus> status, int page) {
        List<ListingStatus> wanted = status == null || status.isEmpty() ? List.of(ListingStatus.values()) : status;
        Page<LivestockAnimal> animals = animalRepository.findByOwnerIdAndStatusIn(userId, wanted,
                PageRequest.of(page, PAGE, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<UUID> ids = ids(animals.getContent());
        Map<UUID, UUID> photos = mapper.firstPhotos(ids);
        Map<UUID, Long> requests = waiting(ids);
        return PageDTO.of(animals, a -> LivestockMapper.toDTO(
                a, null, photos.get(a.getId()), requests.getOrDefault(a.getId(), 0L)));
    }

    /** Tells everybody near by who wants such an animal. Answers with the id of the new one. */
    @Transactional
    public UUID create(UUID userId, AnimalRequestDTO dto) {
        if (animalRepository.countByOwnerIdAndStatusIn(userId, ListingStatus.OPEN) >= MOST_ANIMALS) {
            throw new BusinessRuleException("You already have too many listings");
        }
        LivestockAnimal animal = new LivestockAnimal();
        rules.begin(animal, userId);
        apply(animal, dto);
        animalRepository.saveAndFlush(animal);
        wantedRepository.findByIdIn(ListingRules.distances(
                        wantedRepository.findMatching(animal.getId(), IndiaTime.today())).keySet())
                .forEach(wanted -> notices.match(wanted, animal));
        return animal.getId();
    }

    /** Requests keep the amount they were made with. Those for more animals than are left are closed. */
    @Transactional
    public void update(UUID userId, UUID animalId, AnimalRequestDTO dto) {
        LivestockAnimal animal = lockOwn(userId, animalId);
        ListingRules.requireOpen(animal);
        apply(animal, dto);
        requestService.closeRequestsAbove(animal, animal.getQuantity());
    }

    private void apply(LivestockAnimal a, AnimalRequestDTO dto) {
        rules.apply(a, dto.kindCode(), dto.breedCode(), dto.quantity(), dto.pincode());
        LivestockKind kind = a.getKind();
        Sex sex = kind.getFixedSex() == null ? dto.sex() : kind.getFixedSex();
        if (sex == Sex.MIXED && dto.quantity() == 1) throw new BusinessRuleException("Please choose male or female");
        boolean mother = sex != Sex.MALE && !kind.getIsPoultry();
        boolean milk = mother && kind.getGivesMilk();
        a.setSex(sex);
        a.setAgeMonths(dto.ageMonths());
        a.setPrice(dto.price());
        a.setPriceFor(dto.quantity() == 1 ? PriceFor.EACH : dto.priceFor());
        a.setIsNegotiable(dto.negotiable());
        a.setMilkLitres(milk ? dto.milkLitres() : null);
        a.setCalvings(mother ? dto.calvings() : null);
        a.setIsPregnant(mother && dto.pregnant());
        a.setHasCalf(mother && dto.withCalf());
        a.setIsTrained(kind.getDoesWork() && dto.trained());
        a.setWeightKg(dto.weightKg());
        a.setRaisedFor(kind.getIsPoultry() ? dto.raisedFor() : null);
        a.setIsVaccinated(dto.vaccinated());
        a.setVaccinatedOn(Boolean.TRUE.equals(dto.vaccinated()) ? dto.vaccinatedOn() : null);
        a.setHealthNote(ListingRules.trimmed(dto.healthNote()));
        a.setEarTag(kind.getHasTag() && dto.quantity() == 1 ? dto.earTag() : null);
        a.setDescription(ListingRules.trimmed(dto.description()));
        a.setPlace(dto.place().trim());
    }

    /** Closing it, also because it was sold to somebody else, closes all its requests. */
    @Transactional
    public void setStatus(UUID userId, UUID animalId, ListingStatus status) {
        LivestockAnimal animal = lockOwn(userId, animalId);
        rules.setStatus(animal, status);
        if (status == ListingStatus.CLOSED) requestService.closeRequestsAbove(animal, 0);
    }

    @Transactional
    public void renew(UUID userId, UUID animalId) {
        rules.renew(lockOwn(userId, animalId));
    }

    @Transactional
    public UUID addPhoto(UUID userId, UUID animalId, PhotoDataDTO dto) {
        ListingRules.requireOpen(lockOwn(userId, animalId));
        if (photoRepository.countByAnimalId(animalId) >= MOST_PHOTOS) {
            throw new BusinessRuleException("No more photos can be added");
        }
        LivestockPhoto photo = new LivestockPhoto();
        photo.setAnimalId(animalId);
        photo.setImage(Base64Image.decode(dto.image())
                .orElseThrow(() -> new BusinessRuleException("Please choose a JPEG or PNG picture")));
        return photoRepository.save(photo).getId();
    }

    @Transactional
    public void deletePhoto(UUID userId, UUID animalId, UUID photoId) {
        lockOwn(userId, animalId);
        photoRepository.delete(photoRepository.findById(photoId).filter(p -> p.getAnimalId().equals(animalId))
                .orElseThrow(() -> new ResourceNotFoundException("Photo not found")));
    }

    @Transactional
    public void report(UUID userId, UUID animalId, ReportRequestDTO dto) {
        LivestockAnimal animal = requireVisible(userId, animalId);
        if (animal.getOwnerId().equals(userId)) throw new BusinessRuleException("You cannot report your own listing");
        if (reportRepository.existsByAnimalIdAndReporterId(animalId, userId)) {
            throw new BusinessRuleException("You already reported this listing");
        }
        LivestockReport report = new LivestockReport();
        report.setAnimalId(animalId);
        report.setReporterId(userId);
        report.setReason(dto.reason());
        report.setNote(ListingRules.trimmed(dto.note()));
        reportRepository.save(report);
    }

    // Shared -----------------------------------------------------------------------------------

    /** What is not for sale any more is only seen by the owner and by who had a request about it. */
    private LivestockAnimal requireVisible(UUID userId, UUID animalId) {
        return animalRepository.findById(animalId)
                .filter(a -> ListingRules.isShown(a) || a.getOwnerId().equals(userId)
                        || !requestRepository.findByAnimal_IdAndBuyerIdOrderByRequestNoDesc(animalId, userId).isEmpty())
                .orElseThrow(() -> new ResourceNotFoundException("Animal not found"));
    }

    private LivestockAnimal lockOwn(UUID userId, UUID animalId) {
        LivestockAnimal animal = lock.animal(animalId);
        if (!animal.getOwnerId().equals(userId)) throw new ResourceNotFoundException("Animal not found");
        return animal;
    }

    private Map<UUID, Long> waiting(List<UUID> ids) {
        if (ids.isEmpty()) return Map.of();
        return requestRepository.countWaiting(ids).stream().collect(Collectors.toMap(
                LivestockRequestRepository.Waiting::getAnimalId, LivestockRequestRepository.Waiting::getCount));
    }

    private static List<UUID> ids(List<LivestockAnimal> animals) {
        return animals.stream().map(LivestockAnimal::getId).toList();
    }
}
