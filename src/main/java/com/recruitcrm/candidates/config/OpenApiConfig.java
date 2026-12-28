package com.recruitcrm.candidates.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI talentVaultOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("TalentVault — Candidate Management API")
                        .version("v1")
                        .description("REST API for creating, viewing, updating, soft-deleting, searching, "
                                + "multi-criteria filtering, and annotating candidates in a recruitment pipeline.")
                        .contact(new Contact().name("TalentVault Engineering")));
    }
}
