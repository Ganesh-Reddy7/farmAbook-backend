package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.ai.enums.Topic;
import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Finds the year, the crops, the people and clear topics in a question. Plain rules are exact here, the AI is not. */
@Component
public class QuestionReader {

    private static final Pattern YEAR = Pattern.compile("(?<!\\d)20\\d\\d(?!\\d)");
    private static final List<String> LAST_YEAR = List.of("last year", "previous year",
            "గత సంవత్సర", "గత ఏడాది", "గతేడాది", "పోయిన సంవత్సర", "పోయిన ఏడాది", "కిందటి సంవత్సర", "నిరుడు",
            "पिछले साल", "पिछले वर्ष", "पिछली साल", "गत वर्ष", "बीते साल",
            "gata samvats", "poyina samvats", "poyina edadi", "pichle saal", "pichhle saal", "pichle sal");
    private static final List<String> ALL_YEARS = List.of("all years", "so far", "until now", "till now", "every year",
            "ఇప్పటివరకు", "ఇప్పటి వరకు", "అన్ని సంవత్సరాల", "अब तक", "सभी साल", "सभी वर्ष", "ippati varaku", "ab tak",
            "until today", "till today", "ఈరోజు వరకు", "ఈ రోజు వరకు", "आज तक", "aaj tak");

    private static final List<String> LOAN = List.of("loan", "borrowed", "borrow", "lent", "lend", "debt", "interest",
            "అప్పు", "రుణ", "లోన్", "వడ్డీ", "उधार", "कर्ज", "क़र्ज़", "ऋण", "लोन", "ब्याज", "appu", "udhar", "karz");
    private static final List<String> TRACTOR = List.of("tractor", "ట్రాక్టర్", "ట్రాక్టరు", "ट्रैक्टर", "ट्रेक्टर");
    private static final List<String> EQUIPMENT = List.of("equipment", "implement", "పరికర", "उपकरण", "उपकरणों");
    /** Buying or repairing one is not in the records. */
    private static final List<String> ADVICE = List.of("how to", "should i", "subsidy", "buy", "repair my", "price",
            "కొనాలా", "ధర", "సబ్సిడీ", "खरीदूं", "खरीदना", "सब्सिडी", "कीमत");
    private static final List<String> MANDI = List.of("mandi", "market price", "market rate", "మండి", "మార్కెట్ ధర",
            "మార్కెట్ రేటు", "मंडी", "मण्डी", "बाजार भाव", "बाज़ार भाव");
    private static final List<String> PRICE = List.of("price", "rate", "ధర", "రేటు", "भाव", "दाम", "रेट", "dhara", "bhav");
    private static final List<String> SOLD = List.of("sold", "did i sell", "did i earn", "did i get", "అమ్మిన", "అమ్మాను",
            "बेचा", "बेची", "बेचे");
    private static final List<String> MARKET = List.of("e market", "emarket", "my order", "order", "offer", "my listing",
            "ఆర్డర్", "ఆఫర్", "ఇ మార్కెట్", "ऑर्डर", "ऑफर", "ई मार्केट");

    private static final List<String> GREETINGS = List.of("hello", "hi", "hai", "hey", "namaste", "namaskaram", "thanks",
            "thank you", "good morning", "good evening", "నమస్తే", "నమస్కారం", "హలో", "హాయ్", "ధన్యవాదాలు", "नमस्ते", "नमस्कार",
            "हैलो", "राम राम", "धन्यवाद");
    private static final List<String> WEATHER = List.of("rain", "weather", "వర్షం", "వర్షాలు", "వాన", "వాతావరణం", "बारिश", "मौसम");
    /** Things farmers want advice about, unless the question is about money. */
    private static final List<String> INPUTS = List.of("fertiliser", "fertilizer", "pesticide", "pest", "worm", "insect",
            "disease", "spray", "ఎరువు", "మందు", "పురుగు", "తెగులు", "खाद", "उर्वरक", "कीटनाशक", "दवा", "कीड़े", "रोग");
    private static final List<String> MONEY = List.of("pay", "paid", "spend", "spent", "cost", "expense", "money", "how much",
            "ఖర్చు", "ఎంత", "డబ్బు", "కొన్న", "खर्च", "कितना", "कितने", "कितनी", "पैसा", "पैसे");
    private static final List<String> WHICH = List.of("which", "what", "ఏ", "कौन", "किस");
    private static final List<String> CROP = List.of("crop", "పంట", "फसल", "फसलों", "panta", "fasal");
    private static final List<String> BEST = List.of("best", "better", "most", "profit", "లాభం", "ఎక్కువ", "अच्छी", "ज्यादा",
            "ज़्यादा", "मुनाफा", "लाभ");
    private static final List<String> WORST = List.of("worst", "loss", "losses", "lost", "lose", "least", "lowest", "నష్ట",
            "తక్కువ", "नुकसान", "घाटा", "घाटे", "सबसे कम", "खराब");

    /** Parts of names that are also in questions about something else. */
    private static final Set<String> NOT_A_NAME = Set.of("loan", "crop", "farm", "farmer", "money", "cash", "work",
            "worker", "labour", "labor", "tractor", "client", "other", "self", "the", "for", "from", "and", "last",
            "year", "month", "day", "gold", "test", "అప్పు", "రుణం", "కూలి", "పని", "పంట", "उधार", "कर्ज", "काम", "मजदूर",
            "फसल", "लोन");

    /** The topic when the words leave no doubt, else null. Quicker and safer than the AI. */
    public Topic sureTopic(String question, boolean namesACrop) {
        String text = normalize(question);
        if (GREETINGS.contains(text.trim()) || hasAny(text, WEATHER)) return Topic.OTHER;
        if (hasAny(text, LOAN)) return null;
        if (hasAny(text, MARKET) && !text.contains(" in order ")) return Topic.MARKET;
        if (!hasAny(text, SOLD) && (hasAny(text, MANDI) || namesACrop && hasAny(text, PRICE))) return Topic.MANDI_PRICE;
        if (hasAny(text, INPUTS) && !hasAny(text, MONEY)) return Topic.OTHER;
        if (hasAny(text, WHICH) && hasAny(text, CROP) && (hasAny(text, BEST) || hasAny(text, WORST))) return Topic.CROPS;
        if (hasAny(text, ADVICE)) return null;
        if (hasAny(text, EQUIPMENT)) return Topic.EQUIPMENT;
        return hasAny(text, TRACTOR) ? Topic.TRACTOR : null;
    }

    /** Whether the farmer wants to know the lowest instead of the highest. */
    public boolean asksForWorst(String question) {
        return hasAny(normalize(question), WORST);
    }

    private boolean hasAny(String text, List<String> words) {
        return words.stream().anyMatch(word -> has(text, word));
    }

    /** Whether the question has one of these words. */
    public boolean hasWord(String question, Collection<String> words) {
        String text = normalize(question);
        return words.stream().map(word -> normalize(word).trim()).filter(word -> !word.isEmpty())
                .anyMatch(word -> has(text, word));
    }

    /** The people the question names. The full name counts more than a part of it, which can fit several. */
    public Set<String> people(String question, Collection<String> names) {
        String text = normalize(question);
        Set<String> full = names.stream().filter(name -> isName(normalize(name).trim()))
                .filter(name -> has(text, normalize(name).trim())).collect(Collectors.toCollection(TreeSet::new));
        return !full.isEmpty() ? full : names.stream()
                .filter(name -> Stream.of(normalize(name).trim().split(" ")).anyMatch(w -> isName(w) && has(text, w)))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static boolean isName(String word) {
        return word.length() >= 3 && !NOT_A_NAME.contains(word);
    }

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
    static String normalize(String text) {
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
