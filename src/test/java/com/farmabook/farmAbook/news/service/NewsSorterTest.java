package com.farmabook.farmAbook.news.service;

import com.farmabook.farmAbook.news.enums.NewsTopic;
import com.farmabook.farmAbook.news.service.NewsSorter.Sorted;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Sorts headlines as the sources write them. */
class NewsSorterTest {

    private final NewsSorter sorter = new NewsSorter();

    private Sorted sort(String title) {
        return sorter.sort(title, "", false).orElse(null);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            Onion prices crash 30% in 10 days as kharif arrivals rise                 | PRICES    | Onion
            Cabinet approves hike in Rabi minimum support prices for 2027-28 season   | SCHEMES   |
            Patchy rainfall, low reservoirs threaten rabi output                      | WEATHER   |
            Wheat sowing falls 7.6% so far, raising output concerns                   | CROP_CARE | Wheat
            Himachal Pradesh Records 126 percent Rise in Milk Procurement             | ANIMALS   |
            Centre Raises Employment Guarantee to 175 Days in Drought-Hit Areas       | SCHEMES   |
            Why Rayalaseema farmers block the highway                                 | OTHER     |
            జనవరిలో వరి ధరలు పెరిగాయి                                                      | PRICES    | Paddy
            మామిడి పూత దశలో సమగ్ర యాజమాన్య పద్ధతులు పాటించాలి                                 | CROP_CARE | Mango
            రైతు భరోసా పథకం నిధులు విడుదల                                                  | SCHEMES   |
            తెలుగు రాష్ట్రాల్లో కూరగాయల ధరలు పతనం                                              | PRICES    |
            పశువులను అమ్మేస్తున్న సీమ రైతులు                                                  | ANIMALS   |
            प्याज के दाम महीने भर में 65 फीसदी गिरे                                          | PRICES    | Onion
            गेहूं की बंपर पैदावार के लिए पहली सिंचाई के बाद डालें ये खाद                          | CROP_CARE | Wheat
            यूपी-बिहार में घने कोहरे का अलर्ट, कई राज्यों में बारिश                             | WEATHER   |
            किसानों के लिए चल रही प्रमुख सरकारी योजनाएं                                        | SCHEMES   |
            4 भैंसों से शुरू किया डेयरी बिजनेस                                                | ANIMALS   |
            """)
    void findsTopicAndCrops(String title, NewsTopic topic, String crop) {
        assertThat(sort(title)).isEqualTo(new Sorted(topic, crop == null ? Set.of() : Set.of(crop)));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Online Platforms Must Strengthen Safeguards to Protect Elderly Citizens",
            "RECORD COAL RECEIPT AT THERMAL POWER PLANTS",
            "Rice exporter with 500 farmers to launch IPO",
            "37 మంది ఐఏఎస్‌లకు, 20 మంది ఐపీఎస్‌లకు పదోన్నతి",
            "ఇన్వెస్టర్ల దెబ్బకు కేంద్రానికి భారీగా ఆదాయం!",
            "ముందుకు సాగుతున్న మెట్రో పనులు",
            "सेबी ने नए नियम जारी किए",
            "बीजेपी की बैठक में आम आदमी पर चर्चा",
            "सार्वजनिक क्षेत्र के बैंकों की समीक्षा"})
    void leavesOutOtherNews(String title) {
        assertThat(sort(title)).isNull();
    }

    @Test
    void wordsAreNotFoundInsideOthers() {
        assertThat(sort("मूंगफली के दाम बढ़े").crops()).containsExactly("Groundnut");
        assertThat(sort("Eggs and corner shops: farm news").crops()).isEmpty();
    }

    @Test
    void theSummaryHelpsWhenTheHeadlineSaysNothing() {
        assertThat(sorter.sort("A new hope", "Prices at the mandi rise for farmers", false).orElseThrow().topic())
                .isEqualTo(NewsTopic.PRICES);
        assertThat(sorter.sort("A new hope", "A story from the market", true).orElseThrow().topic())
                .as("one word is not enough").isEqualTo(NewsTopic.OTHER);
        assertThat(sorter.sort("Crispy cutlets", "Buy vegetables from a farmer", false)).isEmpty();
        assertThat(sorter.sort("A new hope", "", true)).as("a source only about farming").isPresent();
    }

    @Test
    void knowsTheCropsOfFarmers() {
        assertThat(sorter.cropsOf(List.of("Tetraploid Cotton", "Diploid Cotton", "Rice", "Makhana; Prickly Waterlily", "Teak")))
                .containsExactlyInAnyOrder("Cotton", "Paddy", "Makhana");
    }

    @Test
    void findsTheSameStoryOfAnotherPublisher() {
        Set<String> story = NewsSorter.wordsOf("Crystal Crop completes acquisition of FMC India");
        assertThat(NewsSorter.sameStory(story,
                NewsSorter.wordsOf("Crystal Crop Protection Completes Acquisition of FMC India"))).isTrue();
        assertThat(NewsSorter.sameStory(story, NewsSorter.wordsOf("Crystal Crop opens a new factory in India"))).isFalse();
        assertThat(NewsSorter.sameStory(NewsSorter.wordsOf("Onion prices"), NewsSorter.wordsOf("Onion prices rise"))).isFalse();
    }
}
