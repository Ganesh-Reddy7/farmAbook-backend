package com.farmabook.farmAbook.news.service;

import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.FinancialYear;
import com.farmabook.farmAbook.cultivation.repository.ParcelCropCycleRepository;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.news.dto.NewsAlertDTO;
import com.farmabook.farmAbook.news.dto.NewsDTO;
import com.farmabook.farmAbook.news.dto.NewsForYouDTO;
import com.farmabook.farmAbook.news.dto.NewsPageDTO;
import com.farmabook.farmAbook.news.entity.NewsArticle;
import com.farmabook.farmAbook.news.enums.NewsTopic;
import com.farmabook.farmAbook.news.repository.NewsArticleRepository;
import com.farmabook.farmAbook.news.repository.SavedNewsRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** The news lists of a user. */
@Service
public class NewsService {

    private static final int PAGE = 20;
    private static final int CROP_NEWS = 5;

    /** Feeds are read every hour, so younger news may still be missing. It counts the next time. */
    private static final Duration LATE = Duration.ofMinutes(90);
    /** Older news is not worth a notification. */
    private static final Duration ALERT_AGE = Duration.ofDays(2);

    private final NewsArticleRepository articles;
    private final SavedNewsRepository saved;
    private final FarmerRepository farmers;
    private final ParcelCropCycleRepository cycles;
    private final NewsSorter sorter;

    public NewsService(NewsArticleRepository articles, SavedNewsRepository saved, FarmerRepository farmers,
                       ParcelCropCycleRepository cycles, NewsSorter sorter) {
        this.articles = articles;
        this.saved = saved;
        this.farmers = farmers;
        this.cycles = cycles;
        this.sorter = sorter;
    }

    @Transactional(readOnly = true)
    public NewsForYouDTO getForYou(UUID userId, Set<String> languages) {
        Set<String> crops = cropsOf(userId);
        NewsPageDTO mine = crops.isEmpty() ? new NewsPageDTO(List.of(), false)
                : page(userId, articles.findAboutCrops(languages, null, crops, PageRequest.of(0, CROP_NEWS)));
        // Some of the latest are already above
        Set<UUID> above = mine.items().stream().map(NewsDTO::id).collect(Collectors.toSet());
        List<NewsDTO> latest = page(userId, articles.findLatest(languages, null, PageRequest.of(0, PAGE + CROP_NEWS)))
                .items().stream().filter(news -> !above.contains(news.id())).limit(PAGE).toList();
        return new NewsForYouDTO(!crops.isEmpty(), mine, latest);
    }

    @Transactional(readOnly = true)
    public NewsPageDTO getNews(UUID userId, Set<String> languages, NewsTopic topic, boolean myCrops, int page) {
        PageRequest wanted = PageRequest.of(Math.max(page, 0), PAGE);
        if (!myCrops) return page(userId, articles.findLatest(languages, topic, wanted));
        Set<String> crops = cropsOf(userId);
        return crops.isEmpty() ? new NewsPageDTO(List.of(), false)
                : page(userId, articles.findAboutCrops(languages, topic, crops, wanted));
    }

    /** News since then about the crops of the farmer, which come first, and about schemes. Null if there is none. */
    @Transactional(readOnly = true)
    public NewsAlertDTO getAlert(UUID userId, Set<String> languages, Instant since) {
        Instant now = Instant.now();
        Instant until = now.minus(LATE);
        Instant oldest = now.minus(ALERT_AGE);
        Set<String> crops = cropsOf(userId);
        List<NewsArticle> found = articles.findForAlert(languages, crops, since.isBefore(oldest) ? oldest : since, until);
        if (found.isEmpty()) return null;
        NewsArticle first = found.stream().filter(a -> !Collections.disjoint(a.getCrops(), crops)).findFirst()
                .orElse(found.get(0));
        return new NewsAlertDTO(toDto(first, false), found.size() - 1, until);
    }

    @Transactional(readOnly = true)
    public NewsPageDTO getSaved(UUID userId, int page) {
        return page(userId, articles.findSaved(userId, PageRequest.of(Math.max(page, 0), PAGE)));
    }

    @Transactional
    public void save(UUID userId, UUID articleId) {
        if (!articles.existsById(articleId)) throw new ResourceNotFoundException("News not found");
        saved.save(userId, articleId);
    }

    @Transactional
    public void unsave(UUID userId, UUID articleId) {
        saved.remove(userId, articleId);
    }

    /** What the farmer has sown this year. Buyers have none. */
    private Set<String> cropsOf(UUID userId) {
        return farmers.findByUser_UserId(userId)
                .map(farmer -> sorter.cropsOf(cycles.findByParcel_Farmer_FarmerIdAndYearAndIsActiveTrue(
                        farmer.getFarmerId(), FinancialYear.of(LocalDate.now()).startYear())
                        .stream().map(cycle -> cycle.getCrop().getCropName()).toList()))
                .orElse(Set.of());
    }

    private NewsPageDTO page(UUID userId, Slice<NewsArticle> found) {
        List<UUID> ids = found.getContent().stream().map(NewsArticle::getId).toList();
        Set<UUID> kept = ids.isEmpty() ? Set.of() : saved.findSavedOf(userId, ids);
        return new NewsPageDTO(found.getContent().stream()
                .map(a -> toDto(a, kept.contains(a.getId()))).toList(), found.hasNext());
    }

    private static NewsDTO toDto(NewsArticle a, boolean saved) {
        return new NewsDTO(a.getId(), a.getTitle(), a.getPublisher(), a.getUrl(), a.getLanguage(), a.getTopic(),
                a.getCrops().stream().sorted().toList(), a.getPublishedAt(), saved);
    }
}
