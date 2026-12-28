package com.farmabook.farmAbook.common.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AppVersionControllerTest {

    @Test
    void tellsTheOldestVersionThatStillWorks() {
        var answer = new AppVersionController(" 1.2.0 ").getVersion().getBody();
        assertThat(answer.getResponse().oldestVersion()).isEqualTo("1.2.0");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "1.2", "v1.2.0", "1.2.0+3", "1,2,0"})
    void refusesToStartWithAVersionTheAppCannotRead(String version) {
        assertThatThrownBy(() -> new AppVersionController(version))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("APP_OLDEST_VERSION");
    }
}
