package com.farmabook.farmAbook.livestock.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.livestock.dto.RatingRequestDTO;
import com.farmabook.farmAbook.livestock.dto.RatingsDTO;
import com.farmabook.farmAbook.livestock.entity.LivestockRating;
import com.farmabook.farmAbook.livestock.entity.LivestockRequest;
import com.farmabook.farmAbook.livestock.enums.LivestockEventType;
import com.farmabook.farmAbook.livestock.enums.RequestSide;
import com.farmabook.farmAbook.livestock.enums.RequestStatus;
import com.farmabook.farmAbook.livestock.repository.LivestockRatingRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

/** After a sale, buyer and seller can rate each other once. */
@Service
public class RatingService {

    private final LivestockRatingRepository ratingRepository;
    private final LivestockLock lock;
    private final LivestockNotices notices;

    public RatingService(LivestockRatingRepository ratingRepository, LivestockLock lock, LivestockNotices notices) {
        this.ratingRepository = ratingRepository;
        this.lock = lock;
        this.notices = notices;
    }

    @Transactional
    public void rate(UUID userId, UUID requestId, RatingRequestDTO dto) {
        LivestockRequest request = lock.request(requestId);
        boolean bySeller = RequestService.sideOf(userId, request) == RequestSide.SELLER;
        if (request.getStatus() != RequestStatus.SOLD) {
            throw new BusinessRuleException("This request has changed in the meantime");
        }
        if (isRated(requestId, bySeller)) throw new BusinessRuleException("You already rated this sale");
        LivestockRating rating = new LivestockRating();
        rating.setRequestId(requestId);
        rating.setBySeller(bySeller);
        rating.setRatedId(bySeller ? request.getBuyerId() : request.getAnimal().getOwnerId());
        rating.setRaterName(bySeller ? request.getAnimal().getOwnerName() : request.getBuyerName());
        rating.setStars(dto.stars());
        rating.setComment(ListingRules.trimmed(dto.comment()));
        ratingRepository.save(rating);
        notices.tell(bySeller ? RequestSide.BUYER : RequestSide.SELLER, LivestockEventType.RATED, request);
    }

    boolean isRated(UUID requestId, boolean bySeller) {
        return ratingRepository.existsByRequestIdAndBySeller(requestId, bySeller);
    }

    /** All ratings of a user, with the latest comments. */
    RatingsDTO ofUser(UUID userId) {
        return with(userId, ratingRepository.findTop10ByRatedIdOrderByCreatedAtDesc(userId));
    }

    /** All ratings of a user, but only the comments about one sale, of both sides. */
    RatingsDTO ofRequest(UUID userId, UUID requestId) {
        return with(userId, ratingRepository.findByRequestIdOrderByCreatedAt(requestId));
    }

    private RatingsDTO with(UUID userId, List<LivestockRating> shown) {
        LivestockRatingRepository.Average all = ratingRepository.findAverage(userId);
        BigDecimal average = all.getStars() == null ? null
                : BigDecimal.valueOf(all.getStars()).setScale(1, RoundingMode.HALF_UP);
        return new RatingsDTO(average, all.getCount(), shown.stream().map(RatingsDTO.Review::of).toList());
    }
}
