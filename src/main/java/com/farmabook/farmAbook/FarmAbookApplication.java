package com.farmabook.farmAbook;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class FarmAbookApplication {

	public static void main(String[] args) {
		SpringApplication.run(FarmAbookApplication.class, args);
	}

}
