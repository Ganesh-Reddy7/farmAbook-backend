package com.farmabook.farmAbook.news.service;

import com.farmabook.farmAbook.news.entity.NewsSource;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.zip.GZIPInputStream;

/** Loads the feeds of the publishers. They only learn that a news reader asked, never who reads. */
@Component
public class NewsFeedClient {

    private static final int MAX_BYTES = 8 * 1024 * 1024;

    private final RestClient client;

    public NewsFeedClient() {
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build());
        requests.setReadTimeout(Duration.ofSeconds(20));
        this.client = RestClient.builder().requestFactory(requests)
                .defaultHeader("User-Agent", "Mozilla/5.0 (compatible; NewsReader/1.0)")
                .defaultHeader("Accept-Encoding", "gzip").build();
    }

    List<FeedItem> fetch(NewsSource source) {
        byte[] body = client.get()
                .uri(URI.create(source.getUrl()))
                .exchange((request, response) -> {
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        throw new IllegalStateException("Answered with " + response.getStatusCode().value());
                    }
                    boolean packed = "gzip".equalsIgnoreCase(response.getHeaders().getFirst("Content-Encoding"));
                    try (InputStream in = packed ? new GZIPInputStream(response.getBody()) : response.getBody()) {
                        byte[] read = in.readNBytes(MAX_BYTES + 1);
                        if (read.length > MAX_BYTES) throw new IOException("The feed is too large");
                        return read;
                    }
                });
        return FeedParser.rss(body, source.getName());
    }
}
