package com.farmabook.farmAbook.news.service;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FeedParserTest {

    private static byte[] file(String name) throws IOException {
        try (var in = FeedParserTest.class.getResourceAsStream("/news/" + name)) {
            return in.readAllBytes();
        }
    }

    @Test
    void readsRss() throws IOException {
        List<FeedItem> items = FeedParser.rss(file("hindi.xml"), "Test News");
        assertThat(items).extracting(FeedItem::url)
                .containsExactly("https://news.test/onion", "https://news.test/a?id=5", "https://news.test/b");
        FeedItem onion = items.get(0);
        assertThat(onion.title()).isEqualTo("प्याज के दाम धड़ाम! ₹5,000 से ₹1,500 क्विंटल पहुंचा भाव");
        assertThat(onion.summary()).isEqualTo("मंडी में प्याज");
        assertThat(onion.publisher()).isEqualTo("Test News");
        assertThat(onion.publishedAt()).isEqualTo(Instant.parse("2026-12-29T06:00:29Z"));
        assertThat(items.get(1).title()).as("escaped twice").contains("गैर-रासायनिक");
        assertThat(items.get(1).publishedAt()).isEqualTo(Instant.parse("2026-12-28T12:50:42Z"));
        assertThat(items.get(2).publishedAt()).isNull();
    }

    @Test
    void readsNoFilesOfThisComputer() {
        String evil = """
                <!DOCTYPE rss [<!ENTITY x SYSTEM "file:///etc/hostname">]>
                <rss><channel><item><title>a &x; b</title><link>https://news.test/x</link></item></channel></rss>""";
        assertThatThrownBy(() -> FeedParser.rss(evil.getBytes(StandardCharsets.UTF_8), "x"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refusesAWebPage() {
        assertThatThrownBy(() -> FeedParser.rss("<html><br></html>".getBytes(), "x"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void leavesOutTheEnglishBesideTelugu() {
        String feed = "<rss><channel><item><title>Land Tax | రైతుకు భూమి శిస్తు</title><link>https://news.test/x</link></item>"
                + "<item><title>Prices | Onion</title><link>https://news.test/y</link></item></channel></rss>";
        assertThat(FeedParser.rss(feed.getBytes(StandardCharsets.UTF_8), "x")).extracting(FeedItem::title)
                .containsExactly("రైతుకు భూమి శిస్తు", "Prices | Onion");
    }

    @Test
    void readsOnlyTheNewestOfALongFeed() {
        String items = "<item><title>News</title><link>https://news.test/x</link></item>".repeat(150);
        assertThat(FeedParser.rss(("<rss><channel>" + items + "</channel></rss>").getBytes(), "x")).hasSize(FeedParser.MAX_ITEMS);
    }
}
