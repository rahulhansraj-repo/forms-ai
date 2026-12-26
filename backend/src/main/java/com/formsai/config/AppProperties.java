package com.formsai.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @Pattern(regexp = "development|test|production") String environment,
        @NotBlank String frontendOrigin,
        String frontendDistDirectory,
        boolean trustProxy,
        @Min(1) @Max(24 * 90) int sessionTtlHours,
        @NotBlank(message = "TOKEN_ENCRYPTION_KEY is required.") String tokenEncryptionKey,
        @Valid Database database,
        @Valid Google google,
        @Valid Ai ai) {

    public AppProperties {
        frontendOrigin = frontendOrigin == null ? null : frontendOrigin.replaceAll("/$", "");
    }

    public record Database(
            @NotBlank(message = "DATABASE_URL is required.") String url,
            boolean ssl,
            @Min(1) @Max(100) int maxConnections) {
    }

    public record Google(String clientId, String clientSecret, @NotBlank String redirectUri) {

        public boolean configured() {
            return !clientId.isEmpty() && !clientSecret.isEmpty();
        }

        public String redirectOrigin() {
            URI uri = URI.create(redirectUri);
            return uri.getScheme() + "://" + uri.getAuthority();
        }
    }

    public record Ai(
            @Pattern(regexp = "|bedrock|rule-based", message = "AI_PROVIDER must be bedrock or rule-based.") String provider,
            String bedrockApiKey,
            @Pattern(regexp = "[a-z]{2}(?:-[a-z]+)+-\\d", message = "BEDROCK_REGION must be an AWS region such as ap-south-1.")
            String bedrockRegion,
            String bedrockModels) {

        public boolean usesBedrock() {
            return provider.isEmpty() ? !bedrockApiKey.isEmpty() : provider.equals("bedrock");
        }

        public List<String> models() {
            return Arrays.stream(bedrockModels.split(",")).map(String::trim).filter(model -> !model.isEmpty()).toList();
        }
    }

    public Duration sessionLifetime() {
        return Duration.ofHours(sessionTtlHours);
    }

    public boolean secureCookies() {
        return "production".equals(environment);
    }

    public boolean rateLimitsEnabled() {
        return !"test".equals(environment);
    }
}
