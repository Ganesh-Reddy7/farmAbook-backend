package com.farmabook.farmAbook.news.service;

import org.springframework.web.util.HtmlUtils;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.ByteArrayInputStream;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Reads the RSS feeds of the publishers. */
final class FeedParser {

    /** Some feeds go back a year; they start with the newest. */
    static final int MAX_ITEMS = 100;

    /** Some feeds send whole articles, in which nearly every word is found. */
    private static final int MAX_SUMMARY = 300;

    private static final Pattern TAGS = Pattern.compile("<[^>]*>");
    private static final Pattern SPACES = Pattern.compile("[\\s\\u00a0]+");
    private static final Pattern TRACKING = Pattern.compile("(?<=[?&])utm_[a-z]+=[^&]*&?");
    private static final Pattern INDIAN_LETTER = Pattern.compile("[\\u0900-\\u097f\\u0c00-\\u0c7f]");

    private FeedParser() {
    }

    static List<FeedItem> rss(byte[] feed, String publisher) {
        XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
        // A feed must not be able to make us read files or other addresses
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        factory.setProperty(XMLInputFactory.IS_COALESCING, true);
        List<FeedItem> items = new ArrayList<>();
        try {
            XMLStreamReader xml = factory.createXMLStreamReader(new ByteArrayInputStream(feed));
            Map<String, String> item = null;
            while (items.size() < MAX_ITEMS && xml.hasNext()) {
                int event = xml.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    boolean plain = xml.getPrefix() == null || xml.getPrefix().isEmpty();
                    if (!plain) continue;
                    if (xml.getLocalName().equals("item")) {
                        item = new HashMap<>();
                    } else if (item != null && List.of("title", "link", "description", "pubDate").contains(xml.getLocalName())) {
                        String name = xml.getLocalName();
                        item.putIfAbsent(name, textOf(xml));
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT && item != null && xml.getLocalName().equals("item")) {
                    add(items, item.get("title"), item.get("link"), publisher, item.get("description"),
                            timeOf(item.get("pubDate")));
                    item = null;
                }
            }
        } catch (XMLStreamException e) {
            // What was read before the mistake is still good
            if (items.isEmpty()) throw new IllegalStateException("The feed is not RSS");
        }
        return items;
    }

    private static String textOf(XMLStreamReader xml) throws XMLStreamException {
        StringBuilder text = new StringBuilder();
        for (int depth = 1; depth > 0; ) {
            switch (xml.next()) {
                case XMLStreamConstants.START_ELEMENT -> depth++;
                case XMLStreamConstants.END_ELEMENT -> depth--;
                case XMLStreamConstants.CHARACTERS, XMLStreamConstants.CDATA -> text.append(xml.getText());
                default -> { }
            }
        }
        return text.toString();
    }

    private static void add(List<FeedItem> items, String title, String url, String publisher, String summary, Instant time) {
        String headline = inOneLanguage(plain(title));
        String address = url == null ? "" : TRACKING.matcher(url.trim()).replaceAll("").replaceAll("[?&]$", "");
        if (headline.isEmpty() || !address.matches("https?://[^\\s\"<>]+") || address.length() > 1000) return;
        String about = plain(summary);
        items.add(new FeedItem(shorten(headline), address, publisher,
                about.substring(0, Math.min(about.length(), MAX_SUMMARY)), time));
    }

    private static String plain(String html) {
        if (html == null) return "";
        // Some feeds escape twice
        String text = HtmlUtils.htmlUnescape(HtmlUtils.htmlUnescape(html));
        return SPACES.matcher(TAGS.matcher(text).replaceAll(" ")).replaceAll(" ").trim();
    }

    /** Telugu publishers add English words for search engines: "Land Tax | రైతుకు ...". */
    private static String inOneLanguage(String title) {
        if (!title.contains("|") || !INDIAN_LETTER.matcher(title).find()) return title;
        for (String part : title.split("\\|")) {
            if (INDIAN_LETTER.matcher(part).find()) return part.trim();
        }
        return title;
    }

    private static String shorten(String title) {
        if (title.length() <= 300) return title;
        int end = title.lastIndexOf(' ', 299);
        return title.substring(0, end > 200 ? end : 299) + "…";
    }

    static Instant timeOf(String text) {
        if (text == null || text.isBlank()) return null;
        String time = text.trim();
        try {
            return (Character.isDigit(time.charAt(0)) && time.contains("T")
                    ? OffsetDateTime.parse(time) : OffsetDateTime.parse(time, DateTimeFormatter.RFC_1123_DATE_TIME)).toInstant();
        } catch (DateTimeException e) {
            return null;
        }
    }
}
