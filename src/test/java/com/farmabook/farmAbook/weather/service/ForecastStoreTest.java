package com.farmabook.farmAbook.weather.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.*;

class ForecastStoreTest {

    private final WeatherFeedClient feed = mock(WeatherFeedClient.class);
    private final ForecastStore store = new ForecastStore(feed);

    private static Forecast loadedAt(LocalDateTime time) throws Exception {
        return WeatherFeedClient.parse(WeatherFeedTest.answer(), time);
    }

    @Test
    void neighboursShareAForecast() throws Exception {
        when(feed.fetch(18, 79.6)).thenReturn(loadedAt(LocalDateTime.now(WeatherService.INDIA)));
        assertThat(store.get(18.01, 79.59)).isSameAs(store.get(17.99, 79.61));
        verify(feed, times(1)).fetch(anyDouble(), anyDouble());
    }

    @Test
    void keepsTheOldForecastWhileTheServiceIsDown() throws Exception {
        Forecast old = loadedAt(LocalDateTime.now(WeatherService.INDIA).minusHours(3));
        when(feed.fetch(anyDouble(), anyDouble())).thenReturn(old).thenThrow(new IllegalStateException());
        assertThat(store.get(18, 79.6)).isSameAs(old);
        assertThat(store.get(18, 79.6)).isSameAs(old);
        assertThat(store.get(18, 79.6)).isSameAs(old);
        verify(feed, times(2).description("not asked again at once")).fetch(anyDouble(), anyDouble());
        assertThatThrownBy(() -> store.get(10, 76)).isInstanceOf(BusinessRuleException.class);
    }
}
