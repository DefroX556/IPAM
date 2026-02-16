package com.ipam.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("IPAM - IP Address Management System API")
                        .version("1.0.0")
                        .description("A backend system for managing IP address allocation and tracking. " +
                                "Supports IPv4 networks, subnet management, IP allocation/deallocation, " +
                                "utilization tracking, search, audit trail, and CSV import/export.")
                        .contact(new Contact()
                                .name("IPAM Intern")
                                .email("intern@evolvingsystems.com")));
    }
}
