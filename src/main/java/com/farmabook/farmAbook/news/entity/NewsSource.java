package com.farmabook.farmAbook.news.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** The RSS feed of a publisher. Added and switched off in the database only. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "news_sources")
public class NewsSource {

    @Id
    private UUID id;

    private String name;

    private String url;

    private String language;

    @Column(name = "farming_only")
    private boolean farmingOnly;

    private boolean enabled;
}
