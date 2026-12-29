package com.farmabook.farmAbook.news.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/** An article a user keeps. It is not deleted while somebody has it. */
@Getter
@NoArgsConstructor
@Entity
@IdClass(SavedNews.Key.class)
@Table(name = "news_saved")
public class SavedNews {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Id
    @Column(name = "article_id")
    private UUID articleId;

    @Column(name = "saved_at")
    private Instant savedAt;

    public record Key(UUID userId, UUID articleId) implements java.io.Serializable {
    }
}
