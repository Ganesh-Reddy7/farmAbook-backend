package com.farmabook.farmAbook.exchange.repository;

import com.farmabook.farmAbook.exchange.entity.ExchangeDeal;
import com.farmabook.farmAbook.exchange.enums.DealStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ExchangeDealRepository extends JpaRepository<ExchangeDeal, UUID> {

    @Query(nativeQuery = true, value = "SELECT nextval('exchange_deal_number_seq')")
    long nextNumber();

    List<ExchangeDeal> findByItem_IdAndStatusIn(UUID itemId, Collection<DealStatus> statuses);

    @EntityGraph(attributePaths = {"item.kind"})
    Page<ExchangeDeal> findByTakerIdAndStatusIn(UUID takerId, Collection<DealStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"item.kind"})
    Page<ExchangeDeal> findByItem_OwnerIdAndStatusIn(UUID ownerId, Collection<DealStatus> statuses, Pageable pageable);

    long countByTakerIdAndStatus(UUID takerId, DealStatus status);

    long countByItem_OwnerIdAndStatus(UUID ownerId, DealStatus status);

    interface Requests {
        UUID getItemId();

        long getCount();
    }

    @Query("""
            select d.item.id as itemId, count(d) as count from ExchangeDeal d
            where d.item.id in :itemIds and d.status = 'REQUESTED' group by d.item.id""")
    List<Requests> countRequests(Collection<UUID> itemIds);

    /** Requests without an answer, and what was agreed but never handed over. */
    @Query("""
            select d.id from ExchangeDeal d
            where (d.status = 'REQUESTED' and d.answerBy < :now)
               or (d.status = 'ACCEPTED' and d.type = 'RENT' and d.toDay < :today)
               or (d.status = 'ACCEPTED' and d.type = 'SALE' and d.acceptedAt < :forgotten)""")
    List<UUID> findForgotten(LocalDateTime now, LocalDate today, LocalDateTime forgotten);

    /** What should be back by now, and was not told yet. */
    @Query("""
            select d.id from ExchangeDeal d
            where d.status = 'HANDED_OVER' and d.toDay <= :today
              and not exists (select 1 from ExchangeEvent e where e.deal = d
                              and (e.type = 'LATE' or (e.type = 'DUE' and d.toDay = :today)))""")
    List<UUID> findToRemind(LocalDate today);

    @Query("""
            select d.id from ExchangeDeal d join User u on u.userId = d.takerId or u.userId = d.item.ownerId
            where u.isActive = false
              and (d.status in ('REQUESTED', 'ACCEPTED') or (d.status = 'HANDED_OVER' and u.userId = d.item.ownerId))""")
    List<UUID> findOfClosedAccounts();
}
