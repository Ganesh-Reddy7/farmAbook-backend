package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.entity.VernacularName;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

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
