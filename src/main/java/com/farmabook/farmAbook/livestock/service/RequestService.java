package com.farmabook.farmAbook.livestock.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.livestock.dto.AskDTO;
import com.farmabook.farmAbook.livestock.dto.NoteDTO;
import com.farmabook.farmAbook.livestock.dto.OfferDTO;
import com.farmabook.farmAbook.livestock.dto.SoldDTO;
import com.farmabook.farmAbook.livestock.entity.LivestockAnimal;
import com.farmabook.farmAbook.livestock.entity.LivestockRequest;
import com.farmabook.farmAbook.livestock.entity.LivestockWanted;
import com.farmabook.farmAbook.livestock.enums.ListingStatus;
import com.farmabook.farmAbook.livestock.enums.LivestockEventType;
import com.farmabook.farmAbook.livestock.enums.PriceFor;
import com.farmabook.farmAbook.livestock.enums.RequestSide;
import com.farmabook.farmAbook.livestock.enums.RequestStatus;
import com.farmabook.farmAbook.livestock.repository.LivestockRequestRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

/**
 * A buyer and a seller find each other. Every step locks the animal first and then checks the status. Several buyers
 * can be accepted for one animal, as they look at it before they decide; selling it closes the other requests.
 */
@Service
public class RequestService {

    static final int HOURS_TO_ANSWER = 48;

    /** Accepted requests where nothing happened are closed after this time. */
    static final int DAYS_TO_MEET = 14;

    private static final int MOST_WAITING = 10;
    private static final String CHANGED = "This request has changed in the meantime";
    private static final String NOT_FOR_SALE = "This animal is no longer for sale";

    private final LivestockRequestRepository requestRepository;
    private final LivestockLock lock;
    private final LivestockNotices notices;
    private final ListingRules rules;

    public RequestService(LivestockRequestRepository requestRepository, LivestockLock lock, LivestockNotices notices,
                          ListingRules rules) {
        this.requestRepository = requestRepository;
        this.lock = lock;
        this.notices = notices;
        this.rules = rules;
    }

    /** A buyer is interested. Answers with the id of the new request. */
    @Transactional
    public UUID ask(UUID buyerId, UUID animalId, AskDTO dto) {
        LivestockAnimal animal = lock.animal(animalId);
        if (animal.getOwnerId().equals(buyerId)) throw new BusinessRuleException("This is your own animal");
        if (requestRepository.countByBuyerIdAndStatusAndBySeller(buyerId, RequestStatus.REQUESTED, false) >= MOST_WAITING) {
            throw new BusinessRuleException("You have too many open requests");
        }
        return create(animal, buyerId, dto.quantity(), dto.amount(), dto.note(), null);
    }

    /** A seller answers somebody who wants such an animal with one of the own ones. */
    @Transactional
    public UUID offer(UUID sellerId, UUID wantedId, OfferDTO dto) {
        LivestockAnimal animal = lock.animal(dto.animalId());
        if (!animal.getOwnerId().equals(sellerId)) throw new ResourceNotFoundException("Animal not found");
        LivestockWanted wanted = lock.wanted(wantedId);
        if (!ListingRules.isShown(wanted)) throw new BusinessRuleException("This is no longer wanted");
        if (wanted.getOwnerId().equals(sellerId)) throw new BusinessRuleException("This is your own post");
        if (!wanted.getKind().getCode().equals(animal.getKind().getCode())) {
            throw new BusinessRuleException("Another kind of animal is wanted");
        }
        if (requestRepository.countByAnimal_OwnerIdAndStatusAndBySeller(sellerId, RequestStatus.REQUESTED, true)
                >= MOST_WAITING) {
            throw new BusinessRuleException("You have too many open requests");
        }
        return create(animal, wanted.getOwnerId(), Math.min(wanted.getQuantity(), animal.getQuantity()), null,
                dto.note(), wantedId);
    }

    private UUID create(LivestockAnimal animal, UUID buyerId, int quantity, BigDecimal offered, String note,
                        UUID wantedId) {
        if (!ListingRules.isShown(animal)) throw new BusinessRuleException(NOT_FOR_SALE);
        boolean together = animal.getPriceFor() == PriceFor.ALL;
        int pieces = together ? animal.getQuantity() : quantity;
        if (pieces > animal.getQuantity()) throw new BusinessRuleException("There are not so many animals left");
        if (requestRepository.findByAnimal_IdAndStatusIn(animal.getId(), RequestStatus.OPEN).stream()
                .anyMatch(q -> q.getBuyerId().equals(buyerId))) {
            throw new BusinessRuleException("There is already a request for this animal");
        }
        User buyer = rules.requireUser(buyerId);
        boolean bySeller = wantedId != null;
        LivestockRequest request = new LivestockRequest();
        request.setRequestNo(requestRepository.nextNumber());
        request.setAnimal(animal);
        request.setWantedId(wantedId);
        request.setBySeller(bySeller);
        request.setBuyerId(buyerId);
        request.setBuyerName(buyer.getUsername());
        request.setBuyerPhone(buyer.getPhone());
        request.setSellerPhone(rules.requireUser(animal.getOwnerId()).getPhone());
        request.setQuantity(pieces);
        BigDecimal listed = together ? animal.getPrice() : animal.getPrice().multiply(BigDecimal.valueOf(pieces));
        request.setAmount(offered != null && animal.getIsNegotiable() ? offered : listed);
        request.setNote(ListingRules.trimmed(note));
        request.setAnswerBy(IndiaTime.now().plusHours(HOURS_TO_ANSWER));
        requestRepository.save(request);
        if (bySeller) notices.tell(RequestSide.BUYER, LivestockEventType.OFFERED, request);
        else notices.tell(RequestSide.SELLER, LivestockEventType.REQUESTED, request);
        return request.getId();
    }

    /** From now on both see phone and place. */
    @Transactional
    public void accept(UUID userId, UUID requestId) {
        LivestockRequest request = lockToAnswer(userId, requestId);
        // The job that closes old requests runs only every few minutes
        if (request.getAnswerBy().isBefore(IndiaTime.now())) throw new BusinessRuleException(CHANGED);
        request.setStatus(RequestStatus.ACCEPTED);
        request.setAcceptedAt(IndiaTime.now());
        tellOther(userId, LivestockEventType.ACCEPTED, request);
    }

    @Transactional
    public void decline(UUID userId, UUID requestId, NoteDTO dto) {
        LivestockRequest request = lockToAnswer(userId, requestId);
        request.setStatus(RequestStatus.DECLINED);
        request.setReasonNote(ListingRules.trimmed(dto.note()));
        tellOther(userId, LivestockEventType.DECLINED, request);
    }

    /** By who asked, or by both once it was accepted. */
    @Transactional
    public void cancel(UUID userId, UUID requestId, NoteDTO dto) {
        LivestockRequest request = lock.request(requestId);
        boolean answers = sideOf(userId, request) == request.answeredBy();
        requireStatus(request, answers ? Set.of(RequestStatus.ACCEPTED) : RequestStatus.OPEN);
        request.setStatus(RequestStatus.CANCELLED);
        request.setReasonNote(ListingRules.trimmed(dto.note()));
        tellOther(userId, LivestockEventType.CANCELLED, request);
    }

    /** Takes the animals off the listing, which closes with the last one. */
    @Transactional
    public void sold(UUID sellerId, UUID requestId, SoldDTO dto) {
        LivestockRequest request = lock.request(requestId);
        if (sideOf(sellerId, request) != RequestSide.SELLER) throw new ResourceNotFoundException("Request not found");
        requireStatus(request, Set.of(RequestStatus.ACCEPTED));
        LivestockAnimal animal = request.getAnimal();
        int left = animal.getQuantity() - request.getQuantity();
        if (left < 0) throw new BusinessRuleException("There are not so many animals left");
        request.setStatus(RequestStatus.SOLD);
        request.setFinalAmount(dto.amount());
        notices.tell(RequestSide.BUYER, LivestockEventType.SOLD, request);
        animal.setQuantity(left);
        if (left == 0) animal.setStatus(ListingStatus.CLOSED);
        closeRequestsAbove(animal, left);
    }

    // For the job ------------------------------------------------------------------------------

    /** Does nothing when the request has changed since. */
    @Transactional
    public void expire(UUID requestId) {
        LivestockRequest request = lock.request(requestId);
        boolean forgotten = switch (request.getStatus()) {
            case REQUESTED -> request.getAnswerBy().isBefore(IndiaTime.now());
            case ACCEPTED -> request.getAcceptedAt().isBefore(IndiaTime.now().minusDays(DAYS_TO_MEET));
            default -> false;
        };
        if (!forgotten) return;
        boolean agreed = request.getStatus() == RequestStatus.ACCEPTED;
        request.setStatus(RequestStatus.EXPIRED);
        // Who did not answer knows it
        if (agreed || request.answeredBy() == RequestSide.SELLER) {
            notices.tell(RequestSide.BUYER, LivestockEventType.EXPIRED, request);
        }
        if (agreed || request.answeredBy() == RequestSide.BUYER) {
            notices.tell(RequestSide.SELLER, LivestockEventType.EXPIRED, request);
        }
    }

    /** For a user who closed the account. */
    @Transactional
    public void cancelOfClosedAccount(UUID requestId) {
        LivestockRequest request = lock.request(requestId);
        if (!RequestStatus.OPEN.contains(request.getStatus())) return;
        request.setStatus(RequestStatus.CANCELLED);
        notices.tell(RequestSide.BUYER, LivestockEventType.CANCELLED, request);
        notices.tell(RequestSide.SELLER, LivestockEventType.CANCELLED, request);
    }

    // For animals, which are locked already ----------------------------------------------------

    /** Nobody should wait for more animals than are left. */
    void closeRequestsAbove(LivestockAnimal animal, int left) {
        for (LivestockRequest request : requestRepository.findByAnimal_IdAndStatusIn(animal.getId(), RequestStatus.OPEN)) {
            if (request.getQuantity() <= left) continue;
            request.setStatus(request.getStatus() == RequestStatus.ACCEPTED
                    ? RequestStatus.CANCELLED : RequestStatus.DECLINED);
            notices.tell(RequestSide.BUYER, LivestockEventType.TAKEN, request);
        }
    }

    // Shared -----------------------------------------------------------------------------------

    private LivestockRequest lockToAnswer(UUID userId, UUID requestId) {
        LivestockRequest request = lock.request(requestId);
        if (sideOf(userId, request) != request.answeredBy()) throw new ResourceNotFoundException("Request not found");
        requireStatus(request, Set.of(RequestStatus.REQUESTED));
        return request;
    }

    private void tellOther(UUID userId, LivestockEventType type, LivestockRequest request) {
        notices.tell(sideOf(userId, request) == RequestSide.BUYER ? RequestSide.SELLER : RequestSide.BUYER, type, request);
    }

    private static void requireStatus(LivestockRequest request, Set<RequestStatus> allowed) {
        if (!allowed.contains(request.getStatus())) throw new BusinessRuleException(CHANGED);
    }

    /** Others do not even learn that the request exists. */
    static RequestSide sideOf(UUID userId, LivestockRequest request) {
        if (request.getBuyerId().equals(userId)) return RequestSide.BUYER;
        if (request.getAnimal().getOwnerId().equals(userId)) return RequestSide.SELLER;
        throw new ResourceNotFoundException("Request not found");
    }
}
