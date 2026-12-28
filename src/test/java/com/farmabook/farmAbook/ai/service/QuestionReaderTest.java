package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.ai.enums.Topic;
import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.entity.VernacularName;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class QuestionReaderTest {

    private final QuestionReader reader = new QuestionReader();
    private final CropMetaData rice = crop("Rice", "Vari", "వరి", "चावल");
    private final CropMetaData cotton = crop("Diploid Cotton", "Patti", "పత్తి", "रुई");
    private final CropMetaData pea = crop("Pea", "Goruchikkudu", "గోరుచిక్కుడు", "मटर");

    @ParameterizedTest
    @CsvSource({
            "What is my profit?, 2026", "Profit last year, 2025", "గత సంవత్సరం లాభం ఎంత?, 2025",
            "पिछले साल का लाभ बताओ, 2025", "pichle saal kitna labh, 2025", "Profit in 2024-25, 2024",
            "2023లో ఎంత ఖర్చు?, 2023", "२०२४ में कितना खर्च, 2024", "Profit in 2030, 2026",
            "Profit so far, ", "अब तक का मुनाफा, ", "ఇప్పటివరకు ఎంత లాభం?, "
    })
    void findsTheYear(String question, Integer year) {
        assertThat(reader.year(question, 2026)).isEqualTo(year);
    }

    @Test
    void findsCropsInEveryLanguage() {
        for (String q : List.of("Profit of RICE?", "వరిలో ఎంత లాభం?", "चावल से कितना मिला", "धान का खर्च", "paddy cost", "vari labham")) {
            assertThat(reader.names(q, rice)).as(q).isTrue();
        }
        for (String q : List.of("How is cotton?", "పత్తి మీద ఖర్చు", "कपास पर कितना खर्च किया?")) {
            assertThat(reader.names(q, cotton)).as(q).isTrue();
            assertThat(reader.names(q, rice)).as(q).isFalse();
        }
    }

    @Test
    void doesNotFindACropInsideAnotherWord() {
        assertThat(reader.names("నేను ఇంకా ఎవరికి కూలి ఇవ్వాలి?", rice)).isFalse(); // to whom
        assertThat(reader.names("What is the price?", rice)).isFalse();
        assertThat(reader.names("My pear trees", pea)).isFalse();
        assertThat(reader.names("Did peas pay off?", pea)).isTrue();
    }

    @Test
    void findsACropOfTheWholeList() {
        CropMetaData wheat = crop("Wheat", null, null, "गेहूँ");
        assertThat(reader.cropIn("गेहूँ से कितना मिला?", List.of(rice, wheat))).isSameAs(wheat);
        assertThat(reader.cropIn("How much profit did I make?", List.of(rice, wheat, cotton))).isNull();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            How much did my tractor earn?        | TRACTOR
            ట్రాక్టర్‌తో ఎంత వచ్చింది?              | TRACTOR
            ट्रैक्टर की कमाई                       | TRACTOR
            Which equipment is best?             | EQUIPMENT
            నా పరికరాల ఆదాయం                     | EQUIPMENT
            Mandi rates today                    | MANDI_PRICE
            आज का मंडी भाव                       | MANDI_PRICE
            Do I have new orders?                | MARKET
            నా ఆర్డర్లు చూపించు                    | MARKET
            How much of my tractor loan is left? |
            Should I buy a tractor?              |
            What should I do in order to profit? |
            How much did I sell at the mandi, did I sell well? |
            Hello                                | OTHER
            नमस्ते!                                | OTHER
            రేపు వర్షం పడుతుందా?                   | OTHER
            Which fertiliser is best for paddy?  | OTHER
            What did I pay for fertiliser?       |
            Hello, what is my profit?            |
            Which crop was the worst?            | CROPS
            ఏ పంటలో నష్టం వచ్చింది?                | CROPS
            What is my profit?                   |
            """)
    void clearWordsNeedNoAi(String question, Topic topic) {
        assertThat(reader.sureTopic(question, false)).isEqualTo(topic);
    }

    @Test
    void aPriceNeedsACrop() {
        assertThat(reader.sureTopic("వరి ధర ఎంత?", true)).isEqualTo(Topic.MANDI_PRICE);
        assertThat(reader.sureTopic("What price did my rice bring when I sold it?", true)).isNull();
        assertThat(reader.sureTopic("What is the price?", false)).isNull();
    }

    @Test
    void findsPeopleByTheirNames() {
        Set<String> names = Set.of("Ramesh Kumar", "Ramesh Reddy", "Bank of Baroda", "Gold loan", "రమేష్", "Al");
        assertThat(reader.people("How much do I owe Ramesh Reddy?", names)).containsExactly("Ramesh Reddy");
        assertThat(reader.people("What about ramesh's wages", names)).containsExactly("Ramesh Kumar", "Ramesh Reddy");
        assertThat(reader.people("రమేష్‌కు ఎంత ఇవ్వాలి?", names)).containsExactly("రమేష్");
        assertThat(reader.people("What do I owe the bank?", names)).containsExactly("Bank of Baroda");
        assertThat(reader.people("Which loan is left of all?", names)).isEmpty();
    }

    private CropMetaData crop(String name, String roman, String telugu, String hindi) {
        CropMetaData crop = new CropMetaData();
        crop.setCropName(name);
        VernacularName te = new VernacularName();
        te.setNameEn(roman);
        te.setNameLocal(telugu);
        VernacularName hi = new VernacularName();
        hi.setName(hindi);
        crop.setVernacularNames(Map.of("tg", te, "hi", hi));
        return crop;
    }
}
