package com.farmabook.farmAbook.news.service;

import com.farmabook.farmAbook.news.enums.NewsTopic;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Decides with the fixed words of resources/news/words.txt what is farming news, its topic and its crops. No AI. */
@Component
public class NewsSorter {

    record Sorted(NewsTopic topic, Set<String> crops) {
    }

    /** With as many words of two topics the first one wins. */
    private static final List<NewsTopic> ORDER = List.of(NewsTopic.ANIMALS, NewsTopic.SCHEMES, NewsTopic.PRICES,
            NewsTopic.WEATHER, NewsTopic.CROP_CARE);

    private static final Pattern NO_WORD = Pattern.compile("[^\\p{L}\\p{M}\\p{N}]+");
    private static final Pattern INVISIBLE = Pattern.compile("[\\u200b-\\u200d\\ufeff]");

    private final List<String> farming = new ArrayList<>();
    private final List<String> notFarming = new ArrayList<>();
    private final Map<NewsTopic, List<String>> topics = new EnumMap<>(NewsTopic.class);
    private final Map<String, List<String>> crops = new LinkedHashMap<>();
    /** Names in the table crops to the names used here. */
    private final Map<String, String> cropNames = new HashMap<>();

    public NewsSorter() {
        String section = "";
        for (String line : lines()) {
            if (line.isBlank() || line.startsWith("#")) continue;
            if (line.startsWith("[")) {
                section = line.substring(1, line.indexOf(']'));
            } else if (section.equals("CROPS")) {
                String[] parts = line.split("[=:]", 3);
                String crop = parts[0].trim();
                for (String name : parts[1].split(",")) cropNames.put(name.trim(), crop);
                crops.put(crop, words(parts[2].replace('|', ',')));
            } else {
                switch (section) {
                    case "FARMING" -> farming.addAll(words(line));
                    case "NOT_FARMING" -> notFarming.addAll(words(line));
                    default -> topics.computeIfAbsent(NewsTopic.valueOf(section), t -> new ArrayList<>()).addAll(words(line));
                }
            }
        }
    }

    private static List<String> lines() {
        try (var in = new ClassPathResource("news/words.txt").getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** As they are looked for in a text: " word " is a whole word, " word" the start of one. */
    private static List<String> words(String line) {
        List<String> found = new ArrayList<>();
        for (String word : line.split(",")) {
            if (word.isBlank()) continue;
            String clean = clean(word);
            boolean start = clean.codePoints().anyMatch(c -> c >= 0x900 && c < 0xd00) && !word.trim().endsWith("!");
            found.add(start ? clean.stripTrailing() : clean);
            if (!start && !word.trim().endsWith("!")) found.add(clean.stripTrailing() + "s ");
        }
        return found;
    }

    static String clean(String text) {
        String plain = INVISIBLE.matcher(Normalizer.normalize(text, Normalizer.Form.NFC)).replaceAll("");
        return " " + NO_WORD.matcher(plain.toLowerCase(Locale.ROOT)).replaceAll(" ").trim() + " ";
    }

    private static long count(List<String> words, String text) {
        return words.stream().filter(text::contains).count();
    }

    private static boolean any(List<String> words, String text) {
        return words.stream().anyMatch(text::contains);
    }

    /** Empty when it is not for farmers. */
    Optional<Sorted> sort(String title, String summary, boolean farmingOnly) {
        String headline = clean(title);
        if (any(notFarming, headline)) return Optional.empty();
        String about = clean(summary == null ? "" : summary);
        // One word of a summary says little: recipes have vegetables too
        NewsTopic topic = topicOf(headline, 1).or(() -> topicOf(headline + about, 2)).orElse(NewsTopic.OTHER);
        Set<String> found = cropsIn(headline);
        boolean wanted = farmingOnly || any(farming, headline) || count(farming, about) > 1 || any(topics.get(NewsTopic.WEATHER), headline)
                || !found.isEmpty() && (topic == NewsTopic.PRICES || topic == NewsTopic.CROP_CARE);
        return wanted ? Optional.of(new Sorted(topic, found)) : Optional.empty();
    }

    private Optional<NewsTopic> topicOf(String text, int atLeast) {
        NewsTopic best = null;
        long most = atLeast - 1;
        for (NewsTopic topic : ORDER) {
            long words = count(topics.get(topic), text);
            if (words > most) {
                best = topic;
                most = words;
            }
        }
        return Optional.ofNullable(best);
    }

    private Set<String> cropsIn(String text) {
        return crops.entrySet().stream().filter(crop -> any(crop.getValue(), text)).map(Map.Entry::getKey)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    /** The crops news can be about, for names of the table crops. */
    public Set<String> cropsOf(Collection<String> names) {
        return names.stream().map(cropNames::get).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** Whether two headlines tell the same story: most of their words are the same. */
    static boolean sameStory(Set<String> one, Set<String> other) {
        int smaller = Math.min(one.size(), other.size());
        if (smaller < 4) return one.equals(other);
        long shared = one.stream().filter(other::contains).count();
        return shared >= 0.6 * (one.size() + other.size() - shared);
    }

    static Set<String> wordsOf(String title) {
        return Arrays.stream(clean(title).trim().split(" ")).filter(word -> !word.isEmpty()).collect(Collectors.toSet());
    }
}
