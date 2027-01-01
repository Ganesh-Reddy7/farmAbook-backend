package com.farmabook.farmAbook.storage.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.repository.UserRepository;
import com.farmabook.farmAbook.storage.dto.ExtensionRequestDTO;
import com.farmabook.farmAbook.storage.dto.StorageBookingRequestDTO;
import com.farmabook.farmAbook.storage.dto.StorageNoteDTO;
import com.farmabook.farmAbook.storage.dto.StorageRatingDTO;
import com.farmabook.farmAbook.storage.dto.StorageResultDTO;
import com.farmabook.farmAbook.storage.dto.StoreRequestDTO;
import com.farmabook.farmAbook.storage.dto.WithdrawRequestDTO;
import com.farmabook.farmAbook.storage.entity.Storage;
import com.farmabook.farmAbook.storage.entity.StorageBooking;
import com.farmabook.farmAbook.storage.entity.StorageRating;
import com.farmabook.farmAbook.storage.entity.StorageWithdrawal;
import com.farmabook.farmAbook.storage.enums.StorageBookingStatus;
import com.farmabook.farmAbook.storage.enums.StorageEventType;
import com.farmabook.farmAbook.storage.enums.StorageSide;
import com.farmabook.farmAbook.storage.repository.StorageBookingRepository;
import com.farmabook.farmAbook.storage.repository.StorageRatingRepository;
import com.farmabook.farmAbook.storage.repository.StorageWithdrawalRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Storing goods, from the request to the end. Every step locks the storage first and then checks the status. */
@Service
public class StorageBookingService {

    static final int HOURS_TO_ANSWER = 48;
    /** Goods that never came are forgotten after this time, so that others can have the space. */
    static final int DAYS_TO_BRING = 14;
    static final int DAYS_TO_REMIND = 7;
    private static final int LONGEST = 60;
    private static final int MOST_REQUESTS = 10;
    private static final String CHANGED = "This booking has changed in the meantime";
    private static final String NO_SPACE = "There is not enough free space in this time";

    private final StorageBookingRepository bookingRepository;
    private final StorageWithdrawalRepository withdrawalRepository;
    private final StorageRatingRepository ratingRepository;
    private final StorageLock storageLock;
    private final StorageNotices notices;
    private final FarmerAccessService farmerAccessService;
    private final UserRepository userRepository;

    public StorageBookingService(StorageBookingRepository bookingRepository,
                                 StorageWithdrawalRepository withdrawalRepository, StorageRatingRepository ratingRepository,
                                 StorageLock storageLock, StorageNotices notices, FarmerAccessService farmerAccessService,
                                 UserRepository userRepository) {
        this.bookingRepository = bookingRepository;
        this.withdrawalRepository = withdrawalRepository;
        this.ratingRepository = ratingRepository;
        this.storageLock = storageLock;
        this.notices = notices;
        this.farmerAccessService = farmerAccessService;
        this.userRepository = userRepository;
    }

    /** Answers with the id of the new booking. */
    @Transactional
    public UUID request(UUID userId, UUID storageId, StorageBookingRequestDTO dto) {
        User farmer = farmerAccessService.requireFarmer(userId).getUser();
        Storage storage = storageLock.lock(storageId);
        if (storage.getOwnerId().equals(userId)) throw new BusinessRuleException("This is your own storage");
        boolean ownerThere = userRepository.findByUserId(storage.getOwnerId())
                .filter(u -> Boolean.TRUE.equals(u.getIsActive())).isPresent();
        if (!storage.isBookable() || !ownerThere) {
            throw new BusinessRuleException("This storage takes no bookings now");
        }
        LocalDate today = StorageSpace.today();
        if (dto.fromDay().isBefore(today) || dto.fromDay().isAfter(today.plusDays(StorageSpace.DAYS_AHEAD))) {
            throw new BusinessRuleException("Please choose other days");
        }
        if (dto.months() < storage.getMinMonths()
                || storage.getMinQuantity() != null && dto.quantity().compareTo(storage.getMinQuantity()) < 0) {
            throw new BusinessRuleException("This storage takes only more or for longer");
        }
        if (bookingRepository.countByFarmerIdAndStatus(userId, StorageBookingStatus.REQUESTED) >= MOST_REQUESTS) {
            throw new BusinessRuleException("You have too many open requests");
        }
        StorageBooking booking = new StorageBooking();
        booking.setStorage(storage);
        booking.setFarmerId(userId);
        booking.setFarmerName(farmer.getUsername());
        booking.setFarmerPhone(farmer.getPhone());
        booking.setGoods(dto.goods().trim());
        booking.setQuantity(dto.quantity());
        booking.setBags(dto.bags());
        booking.setPrice(storage.getPrice());
        booking.setHandling(storage.getHandling());
        booking.setTime(dto.fromDay(), dto.months());
        booking.setNote(StorageMapper.trimmed(dto.note()));
        LocalDateTime answerBy = StorageSpace.now().plusHours(HOURS_TO_ANSWER);
        LocalDateTime firstDayEnds = dto.fromDay().atTime(23, 59);
        booking.setAnswerBy(firstDayEnds.isBefore(answerBy) ? firstDayEnds : answerBy);
        requireSpace(booking, booking.getFromDay(), booking.getToDay(), booking.getQuantity());
        booking.setBookingNo(bookingRepository.nextNumber());
        bookingRepository.save(booking);
        notices.toOwner(StorageEventType.REQUESTED, booking);
        return booking.getId();
    }

    @Transactional
    public void accept(UUID userId, UUID bookingId) {
        StorageBooking booking = lockAs(StorageSide.OWNER, userId, bookingId, StorageBookingStatus.REQUESTED);
        // The job that closes old requests runs only every few minutes
        if (booking.getAnswerBy().isBefore(StorageSpace.now())) throw new BusinessRuleException(CHANGED);
        requireSpace(booking, booking.getFromDay(), booking.getToDay(), booking.getQuantity());
        booking.setStatus(StorageBookingStatus.ACCEPTED);
        notices.toFarmer(StorageEventType.ACCEPTED, booking);
    }

    @Transactional
    public void decline(UUID userId, UUID bookingId, StorageNoteDTO dto) {
        StorageBooking booking = lockAs(StorageSide.OWNER, userId, bookingId, StorageBookingStatus.REQUESTED);
        booking.setStatus(StorageBookingStatus.DECLINED);
        booking.setReasonNote(StorageMapper.trimmed(dto.note()));
        notices.toFarmer(StorageEventType.DECLINED, booking);
    }

    /** Until the goods are there. The owner declines a request and cancels only what was agreed. */
    @Transactional
    public void cancel(UUID userId, UUID bookingId, StorageNoteDTO dto) {
        StorageBooking booking = storageLock.lockBooking(bookingId);
        StorageSide side = sideOf(userId, booking);
        requireStatus(booking, side == StorageSide.FARMER
                ? List.of(StorageBookingStatus.REQUESTED, StorageBookingStatus.ACCEPTED)
                : List.of(StorageBookingStatus.ACCEPTED));
        booking.setStatus(StorageBookingStatus.CANCELLED);
        booking.setReasonNote(StorageMapper.trimmed(dto.note()));
        if (side == StorageSide.FARMER) notices.toOwner(StorageEventType.CANCELLED, booking);
        else notices.toFarmer(StorageEventType.CANCELLED, booking);
    }

    /** The goods arrived and were weighed. The months count from today. */
    @Transactional
    public void store(UUID userId, UUID bookingId, StoreRequestDTO dto) {
        StorageBooking booking = lockAs(StorageSide.OWNER, userId, bookingId, StorageBookingStatus.ACCEPTED);
        booking.setQuantity(dto.quantity());
        booking.setBags(dto.bags());
        booking.setLot(StorageMapper.trimmed(dto.lot()));
        booking.setTime(StorageSpace.today(), booking.getMonths());
        requireSpace(booking, booking.getFromDay(), booking.getToDay(), booking.getQuantity());
        booking.setStoredAt(LocalDateTime.now());
        booking.setStatus(StorageBookingStatus.STORED);
        notices.toFarmer(StorageEventType.STORED, booking);
    }

    /** A part of the goods. The last part is taken out by finishing the booking. */
    @Transactional
    public void takeOut(UUID userId, UUID bookingId, WithdrawRequestDTO dto) {
        StorageBooking booking = lockAs(StorageSide.OWNER, userId, bookingId, StorageBookingStatus.STORED);
        if (dto.quantity().compareTo(booking.getRemaining()) >= 0) {
            throw new BusinessRuleException("This is not less than what is there. Please finish the booking");
        }
        booking.setTakenOut(booking.getTakenOut().add(dto.quantity()));
        saveWithdrawal(booking, dto.quantity(), dto.note());
        notices.toFarmer(StorageEventType.TAKEN_OUT, booking);
    }

    /** The rest was taken out. */
    @Transactional
    public void complete(UUID userId, UUID bookingId, StorageResultDTO dto) {
        StorageBooking booking = lockAs(StorageSide.OWNER, userId, bookingId, StorageBookingStatus.STORED);
        saveWithdrawal(booking, booking.getRemaining(), null);
        booking.setTakenOut(booking.getQuantity());
        booking.setExtraMonths(null);
        booking.setFinalAmount(dto.amount());
        if (dto.paid()) booking.setPaidAt(LocalDateTime.now());
        booking.setStatus(StorageBookingStatus.COMPLETED);
        notices.toFarmer(StorageEventType.COMPLETED, booking);
    }

    private void saveWithdrawal(StorageBooking booking, BigDecimal quantity, String note) {
        StorageWithdrawal withdrawal = new StorageWithdrawal();
        withdrawal.setBookingId(booking.getId());
        withdrawal.setQuantity(quantity);
        withdrawal.setNote(StorageMapper.trimmed(note));
        withdrawalRepository.save(withdrawal);
    }

    @Transactional
    public void markPaid(UUID userId, UUID bookingId) {
        StorageBooking booking = lockAs(StorageSide.OWNER, userId, bookingId, StorageBookingStatus.COMPLETED);
        if (booking.getPaidAt() != null) throw new BusinessRuleException(CHANGED);
        booking.setPaidAt(LocalDateTime.now());
        notices.toFarmer(StorageEventType.PAID, booking);
    }

    // Staying longer ---------------------------------------------------------------------------

    @Transactional
    public void askLonger(UUID userId, UUID bookingId, ExtensionRequestDTO dto) {
        StorageBooking booking = lockAs(StorageSide.FARMER, userId, bookingId, StorageBookingStatus.STORED);
        if (booking.getExtraMonths() != null) throw new BusinessRuleException("You already asked for more time");
        requireLonger(booking, dto.months());
        booking.setExtraMonths(dto.months());
        notices.toOwner(StorageEventType.EXTENSION_ASKED, booking);
    }

    @Transactional
    public void answerLonger(UUID userId, UUID bookingId, boolean accept) {
        StorageBooking booking = lockAs(StorageSide.OWNER, userId, bookingId, StorageBookingStatus.STORED);
        if (booking.getExtraMonths() == null) throw new BusinessRuleException(CHANGED);
        if (accept) {
            requireLonger(booking, booking.getExtraMonths());
            booking.setTime(booking.getFromDay(), booking.getMonths() + booking.getExtraMonths());
        }
        booking.setExtraMonths(null);
        notices.toFarmer(accept ? StorageEventType.EXTENDED : StorageEventType.EXTENSION_DECLINED, booking);
    }

    private void requireLonger(StorageBooking booking, int more) {
        int months = booking.getMonths() + more;
        if (months > LONGEST) throw new BusinessRuleException("Please choose other days");
        requireSpace(booking, booking.getToDay().plusDays(1), booking.getFromDay().plusMonths(months).minusDays(1),
                booking.getRemaining());
    }

    // Rating -----------------------------------------------------------------------------------

    @Transactional
    public void rate(UUID userId, UUID bookingId, StorageRatingDTO dto) {
        StorageBooking booking = lockAs(StorageSide.FARMER, userId, bookingId, StorageBookingStatus.COMPLETED);
        if (ratingRepository.existsById(bookingId)) throw new BusinessRuleException("You already rated this booking");
        StorageRating rating = new StorageRating();
        rating.setBookingId(bookingId);
        rating.setStorageId(booking.getStorage().getId());
        rating.setFarmerName(booking.getFarmerName());
        rating.setStars(dto.stars());
        rating.setComment(StorageMapper.trimmed(dto.comment()));
        ratingRepository.save(rating);
        Storage storage = booking.getStorage();
        storage.setRatingTotal(storage.getRatingTotal() + dto.stars());
        storage.setRatingCount(storage.getRatingCount() + 1);
        notices.toOwner(StorageEventType.RATED, booking);
    }

    // For the job ------------------------------------------------------------------------------

    /** Closes a request nobody answered, or space nobody used. Does nothing when that has changed. */
    @Transactional
    public void expire(UUID bookingId) {
        StorageBooking booking = storageLock.lockBooking(bookingId);
        boolean agreed = booking.getStatus() == StorageBookingStatus.ACCEPTED;
        boolean forgotten = agreed ? booking.getFromDay().isBefore(StorageSpace.today().minusDays(DAYS_TO_BRING))
                : booking.getStatus() == StorageBookingStatus.REQUESTED && booking.getAnswerBy().isBefore(StorageSpace.now());
        if (!forgotten) return;
        booking.setStatus(StorageBookingStatus.EXPIRED);
        notices.toFarmer(StorageEventType.EXPIRED, booking);
        if (agreed) notices.toOwner(StorageEventType.EXPIRED, booking);
    }

    /** Tells both sides some days before the end, and once more when it is over. */
    @Transactional
    public void remind(UUID bookingId) {
        StorageBooking booking = storageLock.lockBooking(bookingId);
        LocalDate today = StorageSpace.today();
        LocalDate end = booking.getToDay();
        if (booking.getStatus() != StorageBookingStatus.STORED || end.isAfter(today.plusDays(DAYS_TO_REMIND))) return;
        boolean late = end.isBefore(today);
        if (end.equals(late ? booking.getLateTold() : booking.getDueTold())) return;
        if (late) booking.setLateTold(end);
        else booking.setDueTold(end);
        StorageEventType type = late ? StorageEventType.LATE : StorageEventType.DUE;
        notices.toFarmer(type, booking);
        notices.toOwner(type, booking);
    }

    /** For a user who closed the account. Goods that are there must still be fetched. */
    @Transactional
    public void cancelOfClosedAccount(UUID bookingId) {
        StorageBooking booking = storageLock.lockBooking(bookingId);
        if (booking.getStatus() != StorageBookingStatus.REQUESTED && booking.getStatus() != StorageBookingStatus.ACCEPTED) {
            return;
        }
        booking.setStatus(StorageBookingStatus.CANCELLED);
        notices.toFarmer(StorageEventType.CANCELLED, booking);
        notices.toOwner(StorageEventType.CANCELLED, booking);
    }

    // Shared -----------------------------------------------------------------------------------

    /** Without counting the booking itself. */
    private void requireSpace(StorageBooking booking, LocalDate from, LocalDate to, BigDecimal quantity) {
        Storage storage = booking.getStorage();
        List<StorageBooking> others = bookingRepository.findByStorage_IdInAndStatusIn(
                        List.of(storage.getId()), StorageBookingStatus.TAKING).stream()
                .filter(b -> !b.getId().equals(booking.getId())).toList();
        if (new StorageSpace(storage.getCapacity(), others, StorageSpace.today()).freeBetween(from, to)
                .compareTo(quantity) < 0) {
            throw new BusinessRuleException(NO_SPACE);
        }
    }

    private StorageBooking lockAs(StorageSide side, UUID userId, UUID bookingId, StorageBookingStatus allowed) {
        StorageBooking booking = storageLock.lockBooking(bookingId);
        if (sideOf(userId, booking) != side) throw new ResourceNotFoundException("Booking not found");
        requireStatus(booking, List.of(allowed));
        return booking;
    }

    private static void requireStatus(StorageBooking booking, List<StorageBookingStatus> allowed) {
        if (!allowed.contains(booking.getStatus())) throw new BusinessRuleException(CHANGED);
    }

    /** Others do not even learn that the booking exists. */
    static StorageSide sideOf(UUID userId, StorageBooking booking) {
        if (booking.getFarmerId().equals(userId)) return StorageSide.FARMER;
        if (booking.getStorage().getOwnerId().equals(userId)) return StorageSide.OWNER;
        throw new ResourceNotFoundException("Booking not found");
    }
}
