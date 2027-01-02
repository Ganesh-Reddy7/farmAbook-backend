package com.farmabook.farmAbook.livestock.service;

import com.farmabook.farmAbook.livestock.repository.LivestockAnimalRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockRequestRepository;
import com.farmabook.farmAbook.livestock.repository.LivestockWantedRepository;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Closes what nobody answered, and ends old listings so that sold animals do not stay in the lists. */
@Slf4j
@Component
public class LivestockJob {

    private final LivestockAnimalRepository animalRepository;
    private final LivestockWantedRepository wantedRepository;
    private final LivestockRequestRepository requestRepository;
    private final RequestService requestService;
    private final LivestockEndService endService;

    public LivestockJob(LivestockAnimalRepository animalRepository, LivestockWantedRepository wantedRepository,
                        LivestockRequestRepository requestRepository, RequestService requestService,
                        LivestockEndService endService) {
        this.animalRepository = animalRepository;
        this.wantedRepository = wantedRepository;
        this.requestRepository = requestRepository;
        this.requestService = requestService;
        this.endService = endService;
    }

    /** One transaction each, so that one failure does not hold up the others. */
    @Scheduled(initialDelayString = "PT4M", fixedDelayString = "PT10M")
    public void run() {
        LocalDateTime now = IndiaTime.now();
        LocalDate today = now.toLocalDate();
        each(requestRepository.findForgotten(now, now.minusDays(RequestService.DAYS_TO_MEET)), requestService::expire);
        each(requestRepository.findOfClosedAccounts(), requestService::cancelOfClosedAccount);
        // In the morning, so that no phone rings at midnight
        if (now.getHour() < 7) return;
        LocalDate soon = today.plusDays(LivestockEndService.DAYS_BEFORE);
        each(animalRepository.findEnded(today), endService::checkAnimal);
        each(animalRepository.findEnding(today, soon), endService::checkAnimal);
        each(wantedRepository.findEnded(today), endService::checkWanted);
        each(wantedRepository.findEnding(today, soon), endService::checkWanted);
    }

    private static void each(List<UUID> ids, Consumer<UUID> step) {
        for (UUID id : ids) {
            try {
                step.accept(id);
            } catch (RuntimeException e) {
                log.error("Could not update {}", id, e);
            }
        }
    }
}
