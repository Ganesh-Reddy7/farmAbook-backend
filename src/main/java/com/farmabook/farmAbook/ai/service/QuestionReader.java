package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Finds the year and the crops in a question. Plain rules are exact here, the AI is not. */
@Component
public class QuestionReader {

    private static final Pattern YEAR = Pattern.compile("(?<!\\d)20\\d\\d(?!\\d)");
    private static final List<String> LAST_YEAR = List.of("last year", "previous year",
            "గత సంవత్సర", "గత ఏడాది", "గతేడాది", "పోయిన సంవత్సర", "పోయిన ఏడాది", "కిందటి సంవత్సర", "నిరుడు",
            "पिछले साल", "पिछले वर्ष", "पिछली साल", "गत वर्ष", "बीते साल",
            "gata samvats", "poyina samvats", "poyina edadi", "pichle saal", "pichhle saal", "pichle sal");
    private static final List<String> ALL_YEARS = List.of("all years", "so far", "until now", "till now", "every year",
            "ఇప్పటివరకు", "ఇప్పటి వరకు", "అన్ని సంవత్సరాల", "अब तक", "सभी साल", "सभी वर्ष", "ippati varaku", "ab tak");

    /** Names farmers use that the crop list does not have. */
    private static final Map<String, String> OTHER_NAMES = Map.of(
            "paddy", "rice", "धान", "rice", "dhan", "rice", "कपास", "cotton", "kapas", "cotton");

    /** The start of the year asked for, null for all years. This year when none is named. */
    public Integer year(String question, int thisYear) {
        String text = normalize(question);
        Matcher named = YEAR.matcher(text);
        if (named.find()) {
            int year = Integer.parseInt(named.group());
            if (year <= thisYear) return year;
        }
        if (LAST_YEAR.stream().anyMatch(text::contains)) return thisYear - 1;
        if (ALL_YEARS.stream().anyMatch(text::contains)) return null;
        return thisYear;
    }

    /** Whether the question names this crop of the farmer. "Cotton" is enough for "Diploid Cotton". */
    public boolean names(String question, CropMetaData crop) {
        String text = normalize(question);
        String english = normalize(crop.getCropName());
        return namesFully(question, crop)
                || Stream.of(english.trim().split("[^a-z]+")).filter(w -> w.length() >= 4).anyMatch(w -> has(text, w))
                || OTHER_NAMES.entrySet().stream()
                        .anyMatch(e -> has(text, e.getKey()) && has(english, e.getValue()))
                || romanNames(crop).anyMatch(name -> has(text, name));
    }

    private Stream<String> romanNames(CropMetaData crop) {
        if (crop.getVernacularNames() == null) return Stream.empty();
        return crop.getVernacularNames().values().stream().filter(Objects::nonNull)
                .map(n -> n.getNameEn()).filter(n -> n != null && n.length() >= 4).map(n -> normalize(n).trim());
    }

    /** The crop of the whole list that the question names, or null. */
    public CropMetaData cropIn(String question, Collection<CropMetaData> crops) {
        return crops.stream().filter(crop -> namesFully(question, crop))
                .max(Comparator.comparingInt(crop -> crop.getCropName().length())).orElse(null);
    }

    private boolean namesFully(String question, CropMetaData crop) {
        String text = normalize(question);
        return Stream.of(crop.getCropName(), crop.getNameInLanguage("te"), crop.getNameInLanguage("hi"))
                .filter(Objects::nonNull).map(name -> normalize(name).trim()).filter(name -> !name.isEmpty())
                .anyMatch(name -> has(text, name));
    }

    /**
     * Whether a word of the text starts with the name. Telugu adds endings to a word ("వరిలో" is "in rice"), and
     * "ఎవరికి" (to whom) must not be taken for "వరి". English and Hindi words have to end too, "pea" is not "pear".
     */
    private boolean has(String text, String name) {
        int at = text.indexOf(" " + name);
        while (at >= 0) {
            String rest = text.substring(at + 1 + name.length());
            boolean telugu = name.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.TELUGU);
            if (telugu || rest.startsWith(" ") || rest.startsWith("s ") || rest.startsWith("es ")) return true;
            at = text.indexOf(" " + name, at + 1);
        }
        return false;
    }

    /** Lower case with single spaces instead of signs, and one at both ends. Digits of all scripts become 0 to 9. */
    private static String normalize(String text) {
        StringBuilder out = new StringBuilder(" ");
        Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT).codePoints().forEach(c -> {
            int type = Character.getType(c);
            boolean part = Character.isLetterOrDigit(c) || type == Character.NON_SPACING_MARK
                    || type == Character.COMBINING_SPACING_MARK;
            if (Character.isDigit(c)) out.append(Character.digit(c, 10));
            else if (part) out.appendCodePoint(c);
            else if (c != 0x200C && c != 0x200D && out.charAt(out.length() - 1) != ' ') out.append(' ');
        });
        return (out.charAt(out.length() - 1) == ' ' ? out : out.append(' ')).toString();
    }
}
