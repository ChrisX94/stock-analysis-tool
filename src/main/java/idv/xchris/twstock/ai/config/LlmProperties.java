package idv.xchris.twstock.ai.config;

import idv.xchris.twstock.ai.client.LlmProvider;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.Map;

@ConfigurationProperties(prefix = "llm")
public record LlmProperties(
        @DefaultValue("LOCAL") LlmProvider defaultProvider,
        LlmProvider fallbackProvider,
        Map<String, Provider> providers
        ){
    public record Provider(String baseUrl,
                           String apiKey,
                           String model,
                           @DefaultValue("60000") int timeoutMs){}
    public Provider get(LlmProvider p) {
        return providers == null ? null : providers.get(p.name().toLowerCase());
    }
}

