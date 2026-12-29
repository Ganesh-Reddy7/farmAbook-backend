package com.farmabook.farmAbook.news.dto;

import com.farmabook.farmAbook.news.enums.NewsTopic;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * @param url   the article on the page of the publisher
 * @param crops English names, for a picture
 */
public record NewsDTO(UUID id, String title, String publisher, String url, String language, NewsTopic topic,
                      List<String> crops, Instant publishedAt, boolean saved) {
}
