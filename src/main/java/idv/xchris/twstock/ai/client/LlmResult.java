package idv.xchris.twstock.ai.client;

public record LlmResult(LlmProvider provider,
                        String model,
                        String content, // model return text(json String)
                        Integer promptTokens, // input tokens
                        Integer completionTokens, // output tokens
                        long latencyMs // time consume
                        ) {}

