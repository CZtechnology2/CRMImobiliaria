package com.crmimobiliario;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CrmImobiliarioApplication {

	public static void main(String[] args) {
		SpringApplication.run(CrmImobiliarioApplication.class, args);
	}

}
