package com.farmabook.farmAbook.news.repository;

import com.farmabook.farmAbook.news.entity.SavedNews;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

public interface SavedNewsRepository extends JpaRepository<SavedNews, SavedNews.Key> {

    @Query("select s.articleId from SavedNews s where s.userId = :userId and s.articleId in :articleIds")
    Set<UUID> findSavedOf(@Param("userId") UUID userId, @Param("articleIds") Collection<UUID> articleIds);

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO news_saved (user_id, article_id) VALUES (:userId, :articleId)
            ON CONFLICT DO NOTHING""")
    void save(@Param("userId") UUID userId, @Param("articleId") UUID articleId);

    @Modifying
    @Query("delete from SavedNews s where s.userId = :userId and s.articleId = :articleId")
    void remove(@Param("userId") UUID userId, @Param("articleId") UUID articleId);
}
