package com.farmabook.farmAbook.news.service;

import java.time.Instant;

/**
 * One entry of a feed.
 *
 * @param summary     only helps to sort it, never stored
 * @param publishedAt null when the feed does not say
 */
record FeedItem(String title, String url, String publisher, String summary, Instant publishedAt) {
}
