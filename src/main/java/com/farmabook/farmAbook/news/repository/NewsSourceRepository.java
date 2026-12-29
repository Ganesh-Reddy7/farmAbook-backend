package com.farmabook.farmAbook.news.repository;

import com.farmabook.farmAbook.news.entity.NewsSource;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NewsSourceRepository extends JpaRepository<NewsSource, UUID> {

    List<NewsSource> findByEnabledTrueOrderByName();
}
