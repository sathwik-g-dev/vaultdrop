package com.sathwik.vaultdrop;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class VaultDropApplication {

    public static void main(String[] args) {
        SpringApplication.run(VaultDropApplication.class, args);
    }
}
