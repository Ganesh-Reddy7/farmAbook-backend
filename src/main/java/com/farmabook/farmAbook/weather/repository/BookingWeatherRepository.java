package com.farmabook.farmAbook.weather.repository;

import com.farmabook.farmAbook.weather.entity.BookingWeather;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BookingWeatherRepository extends JpaRepository<BookingWeather, UUID> {
}
