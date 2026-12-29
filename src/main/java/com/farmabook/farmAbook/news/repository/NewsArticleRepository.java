package com.farmabook.farmAbook.news.repository;

import com.farmabook.farmAbook.news.entity.NewsArticle;
import com.farmabook.farmAbook.news.enums.NewsTopic;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Lists have only news of sources that are switched on. */
public interface NewsArticleRepository extends JpaRepository<NewsArticle, UUID> {

    @Query("""
            select a from NewsArticle a
            where a.source.enabled and a.language in :languages and (:topic is null or a.topic = :topic)
            order by a.publishedAt desc, a.id""")
    Slice<NewsArticle> findLatest(@Param("languages") Collection<String> languages, @Param("topic") NewsTopic topic,
                                  Pageable page);

    @Query("""
            select a from NewsArticle a
            where a.source.enabled and a.language in :languages and (:topic is null or a.topic = :topic)
            and exists (select 1 from NewsArticle b join b.crops c where b = a and c in :crops)
            order by a.publishedAt desc, a.id""")
    Slice<NewsArticle> findAboutCrops(@Param("languages") Collection<String> languages, @Param("topic") NewsTopic topic,
                                      @Param("crops") Collection<String> crops, Pageable page);

    /** About these crops or government schemes, newest first. */
    @Query("""
            select a from NewsArticle a
            where a.source.enabled and a.language in :languages
            and a.publishedAt > :after and a.publishedAt <= :until
            and (a.topic = com.farmabook.farmAbook.news.enums.NewsTopic.SCHEMES
                 or exists (select 1 from NewsArticle b join b.crops c where b = a and c in :crops))
            order by a.publishedAt desc, a.id""")
    List<NewsArticle> findForAlert(@Param("languages") Collection<String> languages, @Param("crops") Collection<String> crops,
                                   @Param("after") Instant after, @Param("until") Instant until);

    @Query("""
            select a from NewsArticle a join SavedNews s on s.articleId = a.id
            where s.userId = :userId and a.source.enabled
            order by s.savedAt desc, a.id""")
    Slice<NewsArticle> findSaved(@Param("userId") UUID userId, Pageable page);

    @Query("select a.url from NewsArticle a where a.url in :urls")
    Set<String> findKnownUrls(@Param("urls") Collection<String> urls);

    @Query("""
            select a.title from NewsArticle a
            where a.source.enabled and a.language = :language and a.publishedAt >= :since""")
    List<String> findTitles(@Param("language") String language, @Param("since") Instant since);

    @Modifying
    @Query("""
            delete from NewsArticle a where a.publishedAt < :before
            and not exists (select 1 from SavedNews s where s.articleId = a.id)""")
    int deleteOld(@Param("before") Instant before);
}
