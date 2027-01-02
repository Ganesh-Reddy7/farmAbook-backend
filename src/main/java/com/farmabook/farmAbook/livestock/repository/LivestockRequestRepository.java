package com.farmabook.farmAbook.livestock.repository;

import com.farmabook.farmAbook.livestock.entity.LivestockRequest;
import com.farmabook.farmAbook.livestock.enums.RequestStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface LivestockRequestRepository extends JpaRepository<LivestockRequest, UUID> {

    @Query(nativeQuery = true, value = "SELECT nextval('livestock_request_number_seq')")
    long nextNumber();

    List<LivestockRequest> findByAnimal_IdAndStatusIn(UUID animalId, Collection<RequestStatus> statuses);

    List<LivestockRequest> findByAnimal_IdAndBuyerIdOrderByRequestNoDesc(UUID animalId, UUID buyerId);

    @EntityGraph(attributePaths = {"animal.kind", "animal.breed"})
    Page<LivestockRequest> findByBuyerIdAndStatusIn(UUID buyerId, Collection<RequestStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"animal.kind", "animal.breed"})
    Page<LivestockRequest> findByAnimal_OwnerIdAndStatusIn(
            UUID ownerId, Collection<RequestStatus> statuses, Pageable pageable);

    long countByBuyerIdAndStatusAndBySeller(UUID buyerId, RequestStatus status, boolean bySeller);

    long countByAnimal_OwnerIdAndStatusAndBySeller(UUID ownerId, RequestStatus status, boolean bySeller);

    @Query("""
            select count(q) from LivestockRequest q
            where q.status = 'ACCEPTED' and (q.buyerId = :userId or q.animal.ownerId = :userId)""")
    long countAccepted(UUID userId);

    interface Waiting {

        UUID getAnimalId();

        long getCount();
    }

    /** Requests of buyers that the seller has not answered. */
    @Query("""
            select q.animal.id as animalId, count(q) as count from LivestockRequest q
            where q.animal.id in :animalIds and q.status = 'REQUESTED' and q.bySeller = false group by q.animal.id""")
    List<Waiting> countWaiting(Collection<UUID> animalIds);

    /** Requests without an answer, and accepted ones where nothing happened. */
    @Query("""
            select q.id from LivestockRequest q
            where (q.status = 'REQUESTED' and q.answerBy < :now)
               or (q.status = 'ACCEPTED' and q.acceptedAt < :forgotten)""")
    List<UUID> findForgotten(LocalDateTime now, LocalDateTime forgotten);

    @Query("""
            select q.id from LivestockRequest q join User u on u.userId = q.buyerId or u.userId = q.animal.ownerId
            where u.isActive = false and q.status in ('REQUESTED', 'ACCEPTED')""")
    List<UUID> findOfClosedAccounts();
}
