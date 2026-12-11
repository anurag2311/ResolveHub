package com.resolvehub;
import org.springframework.context.annotation.*;
import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.*;
@Configuration
public class OpenApiConfig {
    @Bean OpenAPI openAPI() {return new OpenAPI().info(new Info().title("ResolveHub API").version("1.0.0").description("Sign in through /api/auth/login and paste the returned token into Authorize. Account permissions are checked against the database on every protected operation."))
        .components(new Components().addSecuritySchemes("bearerAuth",new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
        .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));}
}
