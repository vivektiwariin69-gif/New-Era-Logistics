package com.NewEraLogistics.NewEraLogistics.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI newEraLogisticsOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("New Era Logistics API")
                        .description("REST API for shipment booking, administration, tracking history, and public shipment tracking.")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("New Era Logistics")
                                .email("support@neweralogistics.com")))
                .components(new Components()
                        .addSecuritySchemes("sessionCookie", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.COOKIE)
                                .name("NEL_SESSION")
                                .description("Session cookie established via POST /api/auth/login")));
    }
}
