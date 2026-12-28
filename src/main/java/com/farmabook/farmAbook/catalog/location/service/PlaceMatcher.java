package com.farmabook.farmAbook.catalog.location.service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Finds our states and districts by the names of public price lists, which are often spelled in another way. */
public final class PlaceMatcher {

    /** Spellings that are too different to compare. */
    private static final Map<String, String> STATES = Map.of(
            "chattisgarh", "chhattisgarh",
            "keralam", "kerala",
            "nctofdelhi", "delhi",
            "orissa", "odisha",
            "pondicherry", "puducherry",
            "uttrakhand", "uttarakhand",
            "andamannicobar", "andamannicobarislands",
            "dadranagarhaveli", "dadranagarhavelidamandiu",
            "damandiu", "dadranagarhavelidamandiu");

    private static final Map<String, String> DISTRICTS = Map.ofEntries(
            Map.entry("ahmednagar", "ahilyanagar"),
            Map.entry("aizwal", "aizawl"),
            Map.entry("allahabad", "prayagraj"),
            Map.entry("amethicsmnagar", "amethi"),
            Map.entry("anantapur", "ananthapuramu"),
            Map.entry("anupur", "anuppur"),
            Map.entry("badaun", "budaun"),
            Map.entry("badgam", "budgam"),
            Map.entry("baleshwar", "balasore"),
            Map.entry("balodabazar", "balodabazarbhatapara"),
            Map.entry("bangalore", "bengaluruurban"),
            Map.entry("bangalorerural", "bengalururural"),
            Map.entry("belgaum", "belagavi"),
            Map.entry("bellary", "ballari"),
            Map.entry("chengalpet", "chengalpattu"),
            Map.entry("cuddapah", "ysrkadapa"),
            Map.entry("dantewada", "dakshinbastardantewada"),
            Map.entry("drbrakonaseema", "drbrambedkarkonaseema"),
            Map.entry("eastchamparan", "purbichamparan"),
            Map.entry("eastchamparanmotihari", "purbichamparan"),
            Map.entry("faizabad", "ayodhya"),
            Map.entry("gulbarga", "kalaburagi"),
            Map.entry("gurgaon", "gurugram"),
            Map.entry("hissar", "hisar"),
            Map.entry("hoshangabad", "narmadapuram"),
            Map.entry("jalor", "jalore"),
            Map.entry("janjgir", "janjgirchampa"),
            Map.entry("jayashankarbhupalpa", "jayashankarbhupalapally"),
            Map.entry("kaimur", "kaimurbhabua"),
            Map.entry("kanker", "uttarbastarkanker"),
            Map.entry("kannuj", "kannauj"),
            Map.entry("kanpur", "kanpurnagar"),
            Map.entry("kanpurrural", "kanpurdehat"),
            Map.entry("kanpururban", "kanpurnagar"),
            Map.entry("karimganj", "sribhumi"),
            Map.entry("kashiramnagar", "kasganj"),
            Map.entry("kawardha", "kabeerdham"),
            Map.entry("khandwa", "khandwaeastnimar"),
            Map.entry("khargone", "khargonewestnimar"),
            Map.entry("khiri", "kheri"),
            Map.entry("komrambheemasifaba", "kumurambheemasifabad"),
            Map.entry("koria", "korea"),
            Map.entry("kutch", "kachchh"),
            Map.entry("lakhimpur", "kheri"),
            Map.entry("lakhimpurkheri", "kheri"),
            Map.entry("maunathbhanjan", "mau"),
            Map.entry("medinipure", "purbamedinipur"),
            Map.entry("medinipurw", "paschimmedinipur"),
            Map.entry("mewat", "nuh"),
            Map.entry("muktsar", "srimuktsarsahib"),
            Map.entry("mysore", "mysuru"),
            Map.entry("narsinghpur", "narsimhapur"),
            Map.entry("nellore", "sripottisriramulunellore"),
            Map.entry("niwadi", "niwari"),
            Map.entry("osmanabad", "dharashiv"),
            Map.entry("pauri", "paurigarhwal"),
            Map.entry("ramanagara", "bengalurusouth"),
            Map.entry("saiha", "siaha"),
            Map.entry("santravinagar", "bhadohi"),
            Map.entry("seraikela", "saraikelakharsawan"),
            Map.entry("shimoga", "shivamogga"),
            Map.entry("spsrnellore", "sripottisriramulunellore"),
            Map.entry("trichy", "tiruchirappalli"),
            Map.entry("tumkur", "tumakuru"),
            Map.entry("tuticorin", "thoothukkudi"),
            Map.entry("westchamparan", "pashchimchamparan"));

    private PlaceMatcher() {
    }

    /** @param ids normalized name to id, see {@link #normalize} */
    public static Optional<UUID> findState(String name, Map<String, UUID> ids) {
        String key = normalize(name);
        return Optional.ofNullable(ids.get(STATES.getOrDefault(key, key)));
    }

    /**
     * The same name, a known other spelling, the name without what is in brackets, or the only one that differs in
     * at most two letters.
     */
    public static Optional<UUID> findDistrict(String name, Map<String, UUID> ids) {
        String key = normalize(name);
        String withoutBrackets = normalize(name.replaceAll("\\(.*", ""));
        for (String candidate : List.of(key, DISTRICTS.getOrDefault(key, key), withoutBrackets,
                DISTRICTS.getOrDefault(withoutBrackets, withoutBrackets))) {
            if (ids.containsKey(candidate)) {
                return Optional.of(ids.get(candidate));
            }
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
