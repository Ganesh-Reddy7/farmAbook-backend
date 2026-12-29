package com.farmabook.farmAbook.news.service;

import com.farmabook.farmAbook.news.entity.NewsArticle;
import com.farmabook.farmAbook.news.entity.NewsSource;
import com.farmabook.farmAbook.news.repository.NewsArticleRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Keeps the farming news of a feed, every story once. */
@Service
public class NewsStore {

    static final Duration KEPT = Duration.ofDays(30);

    /** The same words again after some days are another story, such as the prices of a day. */
    private static final Duration SAME_STORY = Duration.ofDays(3);

    private final NewsArticleRepository articles;
    private final NewsSorter sorter;

    public NewsStore(NewsArticleRepository articles, NewsSorter sorter) {
        this.articles = articles;
        this.sorter = sorter;
    }

    /** Answers with the number of new articles. */
    @Transactional
    public int save(NewsSource source, List<FeedItem> items, Instant now) {
        if (items.isEmpty()) return 0;
        Set<String> known = new HashSet<>(articles.findKnownUrls(items.stream().map(FeedItem::url).toList()));
        List<Set<String>> stories = new ArrayList<>(articles.findTitles(source.getLanguage(), now.minus(SAME_STORY))
                .stream().map(NewsSorter::wordsOf).toList());
        List<NewsArticle> added = new ArrayList<>();
        for (FeedItem item : items) {
            Instant time = item.publishedAt() == null || item.publishedAt().isAfter(now) ? now : item.publishedAt();
            if (time.isBefore(now.minus(KEPT)) || !known.add(item.url())) continue;
            var sorted = sorter.sort(item.title(), item.summary(), source.isFarmingOnly());
            if (sorted.isEmpty()) continue;
            if (time.isAfter(now.minus(SAME_STORY))) {
                Set<String> words = NewsSorter.wordsOf(item.title());
                if (stories.stream().anyMatch(story -> NewsSorter.sameStory(story, words))) continue;
                stories.add(words);
            }
            NewsArticle article = new NewsArticle();
            article.setSource(source);
            article.setPublisher(item.publisher());
            article.setLanguage(source.getLanguage());
            article.setTitle(item.title());
            article.setUrl(item.url());
            article.setTopic(sorted.get().topic());
            article.setPublishedAt(time);
            article.setCrops(sorted.get().crops());
            added.add(article);
        }
        articles.saveAll(added);
        return added.size();
    }

    /** Saved news stay. */
    @Transactional
    public int deleteOld(Instant now) {
        return articles.deleteOld(now.minus(KEPT));
    }
}
