package com.farmabook.farmAbook.mandi.service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Finds our states and districts by the names AGMARKNET uses, which are often spelled in another way. */
public final class PlaceMatcher {

    /** Spellings that are too different to compare. */
    private static final Map<String, String> STATES = Map.of(
            "chattisgarh", "chhattisgarh",
            "nctofdelhi", "delhi",
            "orissa", "odisha",
            "pondicherry", "puducherry",
            "uttrakhand", "uttarakhand",
            "andamannicobar", "andamannicobarislands",
            "dadranagarhaveli", "dadranagarhavelidamandiu",
            "damandiu", "dadranagarhavelidamandiu");

    private PlaceMatcher() {
    }

    /** @param ids normalized name to id, see {@link #normalize} */
    public static Optional<UUID> findState(String name, Map<String, UUID> ids) {
        String key = normalize(name);
        return Optional.ofNullable(ids.get(STATES.getOrDefault(key, key)));
    }

    /** The same name, or the only one that differs in at most two letters. */
    public static Optional<UUID> findDistrict(String name, Map<String, UUID> ids) {
        String key = normalize(name);
        if (ids.containsKey(key)) {
            return Optional.of(ids.get(key));
        }
        if (key.length() < 7) {
            return Optional.empty();
        }
        List<UUID> similar = ids.entrySet().stream()
                .filter(e -> e.getKey().charAt(0) == key.charAt(0) && distance(key, e.getKey()) <= 2)
                .map(Map.Entry::getValue)
                .toList();
        return similar.size() == 1 ? Optional.of(similar.get(0)) : Optional.empty();
    }

    /** Letters only, without "the" and "and". */
    public static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("\\b(the|and)\\b", "").replaceAll("[^a-z]", "");
    }

    /** How many letters have to be added, removed or changed. */
    private static int distance(String a, String b) {
        int[] previous = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            int[] current = new int[b.length() + 1];
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int change = previous[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
                current[j] = Math.min(change, Math.min(previous[j], current[j - 1]) + 1);
            }
            previous = current;
        }
        return previous[b.length()];
    }
}
