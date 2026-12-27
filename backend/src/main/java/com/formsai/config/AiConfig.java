package com.formsai.config;

import com.formsai.client.HttpJsonClient;
import com.formsai.client.bedrock.BedrockClient;
import com.formsai.service.ai.AiProvider;
import com.formsai.service.ai.bedrock.BedrockAiProvider;
import com.formsai.service.ai.bedrock.ModelFallback;
import com.formsai.service.ai.rulebased.RuleBasedAiProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class AiConfig {

    @Bean
    AiProvider aiProvider(AppProperties properties, HttpJsonClient http) {
        AppProperties.Ai settings = properties.ai();
        if (!settings.usesBedrock()) {
            return new RuleBasedAiProvider();
        }
        if (settings.bedrockApiKey().isEmpty()) {
            throw new IllegalStateException("AI_PROVIDER is bedrock but BEDROCK_API_KEY is not set.");
        }
        return new BedrockAiProvider(new BedrockClient(http, settings.bedrockApiKey(), settings.bedrockRegion()),
                new ModelFallback(settings.models()));
    }
}
