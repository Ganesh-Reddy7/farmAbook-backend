package com.farmabook.farmAbook.catalog.crop;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.entity.VernacularName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** State codes are the numbers stored in states.state_code. */
class CropLocalNameTest {

    private final CropMetaData crop = new CropMetaData();

    @BeforeEach
    void setUp() {
        VernacularName telugu = new VernacularName();
        telugu.setNameEn("Kaakara");
        telugu.setNameLocal("కాకర");
        VernacularName hindi = new VernacularName();
        hindi.setName("करेला");
        crop.setCropName("Bitter Gourd");
        crop.setVernacularNames(Map.of("ap", telugu, "hi", hindi));
    }

    @ParameterizedTest
    @CsvSource({
            "28, కాకర",         // Andhra Pradesh
            "AP, కాకర",         // letters still work
            "10, करेला",         // Bihar uses the Hindi list
            "33, Bitter Gourd", // Tamil Nadu: this crop has no Tamil name
            "14, Bitter Gourd", // Manipur: no list for this state
    })
    void usesTheNameOfTheState(String stateCode, String expected) {
        assertThat(crop.getVernacularName(stateCode)).isEqualTo(expected);
    }

    @Test
    void usesEnglishWithoutAState() {
        assertThat(crop.getVernacularName(null)).isEqualTo("Bitter Gourd");
    }

    @Test
    void findsTheNameInALanguage() {
        assertThat(crop.getNameInLanguage("te")).isEqualTo("కాకర"); // from Andhra Pradesh, Telangana has none
        assertThat(crop.getNameInLanguage("hi")).isEqualTo("करेला");
        assertThat(crop.getNameInLanguage("en")).isNull();
    }
}
