package com.farmabook.farmAbook.news.entity;

import com.farmabook.farmAbook.news.enums.NewsTopic;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A headline and where to read the article. The article itself is never stored. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "news_articles")
public class NewsArticle {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_id", nullable = false)
    private NewsSource source;

    private String publisher;

    private String language;

    private String title;

    private String url;

    @Enumerated(EnumType.STRING)
    private NewsTopic topic;

    @Column(name = "published_at")
    private Instant publishedAt;

    @BatchSize(size = 50)
    @ElementCollection
    @CollectionTable(name = "news_article_crops", joinColumns = @JoinColumn(name = "article_id"))
    @Column(name = "crop")
    private Set<String> crops = new HashSet<>();
}
