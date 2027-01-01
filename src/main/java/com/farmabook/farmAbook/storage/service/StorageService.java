package com.farmabook.farmAbook.storage.service;

import com.farmabook.farmAbook.catalog.location.service.PincodeService;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.repository.UserRepository;
import com.farmabook.farmAbook.identity.service.UserService;
import com.farmabook.farmAbook.storage.dto.StorageCardDTO;
import com.farmabook.farmAbook.storage.dto.StorageDetailDTO;
import com.farmabook.farmAbook.storage.dto.StoragePictureDTO;
import com.farmabook.farmAbook.storage.dto.StorageRequestDTO;
import com.farmabook.farmAbook.storage.dto.StorageReviewDTO;
import com.farmabook.farmAbook.storage.dto.StorageTypeDTO;
import com.farmabook.farmAbook.storage.entity.Storage;
import com.farmabook.farmAbook.storage.entity.StorageBooking;
import com.farmabook.farmAbook.storage.entity.StorageDocument;
import com.farmabook.farmAbook.storage.entity.StoragePhoto;
import com.farmabook.farmAbook.storage.entity.StorageType;
import com.farmabook.farmAbook.storage.enums.StorageBookingStatus;
import com.farmabook.farmAbook.storage.enums.StorageSort;
import com.farmabook.farmAbook.storage.enums.StorageStatus;
import com.farmabook.farmAbook.storage.repository.StorageBookingRepository;
import com.farmabook.farmAbook.storage.repository.StorageDocumentRepository;
import com.farmabook.farmAbook.storage.repository.StoragePhotoRepository;
import com.farmabook.farmAbook.storage.repository.StorageRatingRepository;
import com.farmabook.farmAbook.storage.repository.StorageRepository;
import com.farmabook.farmAbook.storage.repository.StorageTypeRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** What owners offer, and how farmers find it. */
@Service
public class StorageService {

    /** Also given to farmers who begin to offer space. */
    public static final String ROLE = "STORAGE_OWNER";
    private static final int PAGE = 20;
    private static final int MOST_PHOTOS = 5;
    private static final int MOST_STORAGES = 20;

    private final StorageRepository storageRepository;
    private final StorageTypeRepository typeRepository;
    private final StoragePhotoRepository photoRepository;
    private final StorageDocumentRepository documentRepository;
    private final StorageBookingRepository bookingRepository;
    private final StorageRatingRepository ratingRepository;
    private final StorageLock storageLock;
    private final StorageMapper mapper;
    private final PincodeService pincodeService;
    private final UserRepository userRepository;
    private final UserService userService;

    public StorageService(StorageRepository storageRepository, StorageTypeRepository typeRepository,
                          StoragePhotoRepository photoRepository, StorageDocumentRepository documentRepository,
                          StorageBookingRepository bookingRepository, StorageRatingRepository ratingRepository,
                          StorageLock storageLock, StorageMapper mapper, PincodeService pincodeService,
                          UserRepository userRepository, UserService userService) {
        this.storageRepository = storageRepository;
        this.typeRepository = typeRepository;
        this.photoRepository = photoRepository;
        this.documentRepository = documentRepository;
        this.bookingRepository = bookingRepository;
        this.ratingRepository = ratingRepository;
        this.storageLock = storageLock;
        this.mapper = mapper;
        this.pincodeService = pincodeService;
        this.userRepository = userRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<StorageTypeDTO> getTypes() {
        return typeRepository.findByIsActiveTrueOrderByPosition().stream()
                .map(t -> new StorageTypeDTO(t.getCode(), t.getName().text(), t.getAbout().text(), t.getLicence().text(),
                        t.getIsCooled())).toList();
    }

    // Finding ----------------------------------------------------------------------------------

    /**
     * Storages within so many kilometres. With a quantity only those that have this space free for the months from the
     * day on, which is today without one.
     */
    @Transactional
    public PageDTO<StorageCardDTO> search(String pincode, int radius, String type, BigDecimal quantity, LocalDate from,
                                          int months, String text, StorageSort sort, int page) {
        pincodeService.require(pincode);
        Map<UUID, Double> distances = new HashMap<>();
        storageRepository.findNearby(pincode, radius, type, StorageMapper.trimmed(text))
                .forEach(n -> distances.put(n.getId(), n.getDistance()));
        LocalDate today = StorageSpace.today();
        LocalDate first = from == null || from.isBefore(today) ? today : from;
        // There are few in one region, so they are compared here and not in the database
        List<Storage> storages = storageRepository.findByIdIn(distances.keySet());
        Map<UUID, BigDecimal> free = freeSpace(storages, first, first.plusMonths(Math.max(1, months)).minusDays(1));
        Comparator<Storage> nearest = Comparator.comparing((Storage s) -> Math.round(distances.get(s.getId())))
                .thenComparing(Storage::getName).thenComparing(Storage::getId);
        List<Storage> fitting = storages.stream()
                .filter(s -> quantity == null || fits(s, quantity, free.get(s.getId())))
                .sorted(switch (sort) {
                    case NEAREST -> nearest;
                    case CHEAPEST -> Comparator.comparing(Storage::getPrice).thenComparing(nearest);
                    case BEST_RATED -> Comparator.comparing(Storage::getRating,
                            Comparator.nullsLast(Comparator.<BigDecimal>reverseOrder())).thenComparing(nearest);
                }).toList();
        int start = Math.min(Math.max(page, 0) * PAGE, fitting.size());
        int end = Math.min(start + PAGE, fitting.size());
        List<Storage> shown = fitting.subList(start, end);
        Map<UUID, UUID> photos = mapper.firstPhotos(shown.stream().map(Storage::getId).toList());
        return new PageDTO<>(shown.stream().map(s -> StorageMapper.toCard(s,
                (int) Math.round(distances.get(s.getId())), free.get(s.getId()), photos.get(s.getId()))).toList(),
                end < fitting.size());
    }

    private static boolean fits(Storage s, BigDecimal quantity, BigDecimal free) {
        return free.compareTo(quantity) >= 0
                && (s.getMinQuantity() == null || s.getMinQuantity().compareTo(quantity) <= 0);
    }

    private Map<UUID, BigDecimal> freeSpace(List<Storage> storages, LocalDate from, LocalDate to) {
        if (storages.isEmpty()) return Map.of();
        LocalDate today = StorageSpace.today();
        Map<UUID, List<StorageBooking>> bookings = bookingRepository.findByStorage_IdInAndStatusIn(
                        storages.stream().map(Storage::getId).toList(), StorageBookingStatus.TAKING).stream()
                .collect(Collectors.groupingBy(b -> b.getStorage().getId()));
        return storages.stream().collect(Collectors.toMap(Storage::getId, s -> new StorageSpace(
                s.getCapacity(), bookings.getOrDefault(s.getId(), List.of()), today).freeBetween(from, to)));
    }

    /** @param pincode where the user is, for the distance, optional */
    @Transactional
    public StorageDetailDTO getDetail(UUID userId, UUID storageId, String pincode) {
        Storage storage = requireVisible(userId, storageId);
        return toDetail(storage, storage.getOwnerId().equals(userId), pincodeService.find(pincode)
                .map(p -> (int) Math.round(p.distanceTo(storage.getPincode()))).orElse(null));
    }

    StorageDetailDTO toDetail(Storage s, boolean mine, Integer distance) {
        LocalDate today = StorageSpace.today();
        List<UUID> photos = photoRepository.findInfo(List.of(s.getId())).stream()
                .map(StoragePhotoRepository.Info::getId).toList();
        return new StorageDetailDTO(
                StorageMapper.toCard(s, distance, freeSpace(List.of(s), today, today).get(s.getId()),
                        photos.isEmpty() ? null : photos.get(0)),
                mine, s.getAbout(), s.getPhone(), s.getPincode().getPincode(), s.getPlace(), s.getHandling(),
                s.getMinQuantity(), s.getMinMonths(), s.getIsInsured(), s.getGivesReceipt(), s.getOpensAt(),
                s.getClosesAt(), s.getClosedWeekday(), mine ? s.getLicenceNumber() : null, mine ? s.getStatusNote() : null,
                photos, ratingRepository.findTop20ByStorageIdOrderByCreatedAtDesc(s.getId()).stream()
                        .map(StorageReviewDTO::of).toList());
    }

    /** Quintals that are free for the months from the day on. */
    @Transactional(readOnly = true)
    public BigDecimal getFree(UUID userId, UUID storageId, LocalDate from, int months) {
        Storage storage = requireVisible(userId, storageId);
        return freeSpace(List.of(storage), from, from.plusMonths(Math.max(1, months)).minusDays(1))
                .get(storageId).max(BigDecimal.ZERO);
    }

    @Transactional(readOnly = true)
    public StoragePictureDTO getPhoto(UUID userId, UUID photoId, boolean admin) {
        StoragePhoto photo = photoRepository.findById(photoId)
                .orElseThrow(() -> new ResourceNotFoundException("Photo not found"));
        if (!admin) requireVisible(userId, photo.getStorageId());
        return new StoragePictureDTO(Base64Image.encode(photo.getImage()));
    }

    // Offering ---------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<StorageCardDTO> getMine(UUID userId) {
        List<Storage> storages = storageRepository.findByOwnerIdOrderByCreatedAt(userId);
        LocalDate today = StorageSpace.today();
        Map<UUID, BigDecimal> free = freeSpace(storages, today, today);
        Map<UUID, UUID> photos = mapper.firstPhotos(storages.stream().map(Storage::getId).toList());
        return storages.stream()
                .map(s -> StorageMapper.toCard(s, null, free.get(s.getId()), photos.get(s.getId()))).toList();
    }

    /** The first storage makes any user an owner. Answers with the id of the new storage. */
    @Transactional
    public UUID create(UUID userId, StorageRequestDTO dto) {
        List<Storage> mine = storageRepository.findByOwnerIdOrderByCreatedAt(userId);
        if (mine.size() >= MOST_STORAGES) throw new BusinessRuleException("You already offer too many storages");
        User user = userRepository.findByUserId(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        userService.assignRole(user, ROLE);
        Storage storage = new Storage();
        storage.setOwnerId(userId);
        apply(storage, dto);
        return storage.getId();
    }

    /** Bookings keep their price. Another licence has to be approved again, and farmers do not see it until then. */
    @Transactional
    public void update(UUID userId, UUID storageId, StorageRequestDTO dto) {
        Storage storage = lockOwn(userId, storageId);
        BigDecimal promised = storage.getCapacity().subtract(new StorageSpace(storage.getCapacity(), taking(storageId),
                StorageSpace.today()).freeBetween(StorageSpace.today(), StorageSpace.today().plusYears(5)));
        if (dto.capacity().compareTo(promised) < 0) {
            throw new BusinessRuleException("More space is already promised to farmers");
        }
        apply(storage, dto);
    }

    private void apply(Storage s, StorageRequestDTO dto) {
        if (!dto.closesAt().isAfter(dto.opensAt())) throw new BusinessRuleException("It must close after it opens");
        StorageType type = typeRepository.findById(dto.typeCode()).filter(StorageType::getIsActive)
                .orElseThrow(() -> new ResourceNotFoundException("Kind not found"));
        BigDecimal low = type.getIsCooled() ? dto.temperatureLow() : null;
        BigDecimal high = type.getIsCooled() ? dto.temperatureHigh() : null;
        if (type.getIsCooled() && (low == null || high == null || low.compareTo(high) > 0)) {
            throw new BusinessRuleException("Please enter the lowest and the highest temperature");
        }
        String licence = dto.licenceNumber().trim();
        boolean check = s.getId() == null || s.getStatus() == StorageStatus.REJECTED
                || !licence.equals(s.getLicenceNumber()) || !type.getCode().equals(s.getType().getCode());
        if (check && dto.document() == null) {
            throw new BusinessRuleException("Please add a photo of the document");
        }
        s.setType(type);
        s.setName(dto.name().trim());
        s.setPhone(dto.phone());
        s.setAbout(StorageMapper.trimmed(dto.about()));
        s.setGoods(dto.goods().trim());
        s.setPincode(pincodeService.require(dto.pincode()));
        s.setPlace(dto.place().trim());
        s.setCapacity(dto.capacity());
        s.setPrice(dto.price());
        s.setHandling(dto.handling());
        s.setMinQuantity(dto.minQuantity());
        s.setMinMonths(dto.minMonths());
        s.setTemperatureLow(low);
        s.setTemperatureHigh(high);
        s.setIsInsured(dto.insured());
        s.setGivesReceipt(dto.givesReceipt());
        s.setOpensAt(dto.opensAt());
        s.setClosesAt(dto.closesAt());
        s.setClosedWeekday(dto.closedWeekday());
        s.setLicenceNumber(licence);
        // What an admin has stopped stays so. A document that waits can be replaced
        boolean submits = s.getStatus() != StorageStatus.STOPPED
                && (check || s.getStatus() == StorageStatus.PENDING && dto.document() != null);
        if (submits) {
            s.setStatus(StorageStatus.PENDING);
            s.setStatusNote(null);
            s.setSubmittedAt(StorageSpace.now());
        }
        storageRepository.save(s);
        if (submits) {
            documentRepository.save(new StorageDocument(s.getId(), decode(dto.document())));
        }
    }

    /** Closing keeps all bookings and only stops new ones. */
    @Transactional
    public void setOpen(UUID userId, UUID storageId, boolean open) {
        lockOwn(userId, storageId).setIsOpen(open);
    }

    @Transactional
    public UUID addPhoto(UUID userId, UUID storageId, StoragePictureDTO dto) {
        lockOwn(userId, storageId);
        if (photoRepository.countByStorageId(storageId) >= MOST_PHOTOS) {
            throw new BusinessRuleException("No more photos can be added");
        }
        StoragePhoto photo = new StoragePhoto();
        photo.setStorageId(storageId);
        photo.setImage(decode(dto.image()));
        return photoRepository.save(photo).getId();
    }

    @Transactional
    public void deletePhoto(UUID userId, UUID storageId, UUID photoId) {
        lockOwn(userId, storageId);
        photoRepository.delete(photoRepository.findById(photoId).filter(p -> p.getStorageId().equals(storageId))
                .orElseThrow(() -> new ResourceNotFoundException("Photo not found")));
    }

    // Shared -----------------------------------------------------------------------------------

    /** Others than approved ones are only seen by the owner and by who has a booking there. */
    private Storage requireVisible(UUID userId, UUID storageId) {
        return storageRepository.findById(storageId)
                .filter(s -> s.getStatus() == StorageStatus.APPROVED || s.getOwnerId().equals(userId)
                        || bookingRepository.existsByStorage_IdAndFarmerId(storageId, userId))
                .orElseThrow(() -> new ResourceNotFoundException("Storage not found"));
    }

    private Storage lockOwn(UUID userId, UUID storageId) {
        Storage storage = storageLock.lock(storageId);
        if (!storage.getOwnerId().equals(userId)) throw new ResourceNotFoundException("Storage not found");
        return storage;
    }

    private List<StorageBooking> taking(UUID storageId) {
        return bookingRepository.findByStorage_IdInAndStatusIn(List.of(storageId), StorageBookingStatus.TAKING);
    }

    private static byte[] decode(String image) {
        return Base64Image.decode(image)
                .orElseThrow(() -> new BusinessRuleException("Please choose a JPEG or PNG picture"));
    }
}
