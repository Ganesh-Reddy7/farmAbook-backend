package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.common.util.FinancialYear;

import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds days, weeks and months in a question, such as "last month" or "June to August". Whole years are left out. */
@Component
public class PeriodReader {

    private static final String LAST = " (?:last|past|previous|గత|పోయిన|కిందటి|पिछले|पिछली|gata|poyina|pichle|pichhle) ";
    private static final String DAY = "(?:days?|రోజు|दिन|roju|din)";
    private static final String WEEK = "(?:weeks?|వార|हफ्त|हफ़्त|सप्ताह|vaaram|varam|hafte)";
    private static final String MONTH = "(?:months?|నెల|महीन|माह|nela|mahin)";
    private static final Pattern SOME = Pattern.compile(LAST + "(\\d{1,2}|two|three|six) (" + DAY + "|" + WEEK + "|" + MONTH + ")");
    private static final Pattern LAST_WEEK = Pattern.compile(LAST + WEEK);
    private static final Pattern LAST_MONTH = Pattern.compile(LAST + MONTH);
    private static final String THIS = " (?:this|ఈ|इस|ee|is) ";
    private static final Pattern THIS_WEEK = Pattern.compile(THIS + WEEK);
    private static final Pattern THIS_MONTH = Pattern.compile(THIS + MONTH);
    private static final Pattern TODAY = Pattern.compile(" (?:today|today s|ఈరోజు|ఈ రోజు|నేడు|आज|ee roju|aaj)(?! (?:तक|tak|వరకు))");
    private static final Pattern UNTIL_TODAY = Pattern.compile(" (?:until|till) today | (?:ఈరోజు|ఈ రోజు) వరకు ");
    private static final Pattern YESTERDAY = Pattern.compile(" (?:yesterday|నిన్న|कल|ninna|kal) ?");
    private static final Map<String, Integer> NUMBERS = Map.of("two", 2, "three", 3, "six", 6);
    private static final Pattern YEAR = Pattern.compile("20\\d\\d");

    /** The names of each month. Telugu words can have an ending, the others are complete. */
    private static final List<Set<String>> MONTHS = List.of(
            Set.of("january", "jan", "జనవరి", "जनवरी"),
            Set.of("february", "feb", "ఫిబ్రవరి", "फरवरी", "फ़रवरी"),
            Set.of("march", "మార్చి", "मार्च"),
            Set.of("april", "apr", "ఏప్రిల్", "अप्रैल"),
            Set.of("may", "మే", "मई"),
            Set.of("june", "jun", "జూన్", "जून"),
            Set.of("july", "jul", "జూలై", "జులై", "जुलाई"),
            Set.of("august", "aug", "ఆగస్టు", "ఆగష్టు", "अगस्त"),
            Set.of("september", "sept", "sep", "సెప్టెంబర్", "సెప్టెంబరు", "सितंबर", "सितम्बर"),
            Set.of("october", "oct", "అక్టోబర్", "అక్టోబరు", "अक्टूबर", "अक्तूबर"),
            Set.of("november", "nov", "నవంబర్", "నవంబరు", "नवंबर", "नवम्बर"),
            Set.of("december", "dec", "డిసెంబర్", "డిసెంబరు", "दिसंबर", "दिसम्बर"));
    private static final Set<String> BEFORE_MAY = Set.of("in", "of", "since", "from", "to", "last", "during", "until",
            "till", "and", "this");

    /** Null when the question has none. {@code lastYear} is true when it is about the year before. */
    public DateRange find(String question, LocalDate today, boolean lastYear) {
        String text = QuestionReader.normalize(question);
        DateRange months = months(text.trim().split(" "), today, lastYear);
        if (months != null) return months;

        Matcher some = SOME.matcher(text);
        if (some.find()) {
            int count = NUMBERS.containsKey(some.group(1)) ? NUMBERS.get(some.group(1)) : Integer.parseInt(some.group(1));
            if (count > 0) {
                LocalDate before = some.group(2).matches(DAY) ? today.minusDays(count)
                        : some.group(2).matches(WEEK) ? today.minusWeeks(count) : today.minusMonths(count);
                return new DateRange(before.plusDays(1), today);
            }
        }
        if (LAST_MONTH.matcher(text).find()) return whole(YearMonth.from(today).minusMonths(1));
        if (THIS_MONTH.matcher(text).find()) return whole(YearMonth.from(today));
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        if (LAST_WEEK.matcher(text).find()) return new DateRange(monday.minusWeeks(1), monday.minusDays(1));
        if (THIS_WEEK.matcher(text).find()) return new DateRange(monday, monday.plusDays(6));
        if (YESTERDAY.matcher(text).find()) return new DateRange(today.minusDays(1), today.minusDays(1));
        if (TODAY.matcher(text).find() && !UNTIL_TODAY.matcher(text).find()) return new DateRange(today, today);
        return null;
    }

    private DateRange whole(YearMonth month) {
        return new DateRange(month.atDay(1), month.atEndOfMonth());
    }

    /** One month, or from the first to the last one named. Without a year it is the latest that has begun. */
    private DateRange months(String[] words, LocalDate today, boolean lastYear) {
        List<Integer> months = new ArrayList<>();
        List<Integer> places = new ArrayList<>();
        for (int i = 0; i < words.length; i++) {
            int month = month(words, i);
            if (month > 0) {
                months.add(month);
                places.add(i);
            }
        }
        if (months.isEmpty()) return null;
        int last = months.size() - 1;
        YearMonth newest = lastYear ? YearMonth.from(new FinancialYear(FinancialYear.of(today).startYear() - 1).end())
                : YearMonth.from(today);
        YearMonth end = withYear(words, places.get(last), months.get(last));
        if (end == null) end = anyYear(words, months.get(last));
        if (end == null) end = latest(months.get(last), newest);
        if (last == 0) return whole(end);
        YearMonth start = withYear(words, places.get(0), months.get(0));
        if (start == null || start.isAfter(end)) start = latest(months.get(0), end);
        return new DateRange(start.atDay(1), end.atEndOfMonth());
    }

    private static YearMonth latest(int month, YearMonth notAfter) {
        YearMonth found = notAfter.withMonth(month);
        return found.isAfter(notAfter) ? found.minusYears(1) : found;
    }

    /** "June 2025" */
    private static YearMonth withYear(String[] words, int place, int month) {
        return place + 1 < words.length && YEAR.matcher(words[place + 1]).matches()
                ? inYear(words, place + 1, month) : null;
    }

    private static YearMonth anyYear(String[] words, int month) {
        for (int i = 0; i < words.length; i++) {
            if (words[i].length() >= 4 && YEAR.matcher(words[i].substring(0, 4)).matches()) return inYear(words, i, month);
        }
        return null;
    }

    /** "2025-26" is a financial year, "2025" a calendar year. */
    private static YearMonth inYear(String[] words, int place, int month) {
        int year = Integer.parseInt(words[place].substring(0, 4));
        boolean financial = place + 1 < words.length
                && Set.of(String.valueOf(year + 1), "%02d".formatted((year + 1) % 100)).contains(words[place + 1]);
        return YearMonth.of(financial && month < 4 ? year + 1 : year, month);
    }

    private static int month(String[] words, int i) {
        String word = words[i];
        // "How may I ..." is not the month
        if (word.equals("may") && !(i > 0 && BEFORE_MAY.contains(words[i - 1])
                || i + 1 < words.length && YEAR.matcher(words[i + 1]).matches())) return 0;
        for (int m = 0; m < 12; m++) {
            for (String name : MONTHS.get(m)) {
                boolean ending = name.length() > 3 && Character.UnicodeScript.of(name.codePointAt(0)) == Character.UnicodeScript.TELUGU;
                if (word.equals(name) || ending && word.startsWith(name) || name.equals("మే") && word.equals("మేలో")) return m + 1;
            }
        }
        return 0;
    }
}
