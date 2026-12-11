package idv.xchris.twstock.ai.client;

import idv.xchris.twstock.ai.config.LlmProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Slf4j
@Component
public class LlmClient {

    private final Map<LlmProvider, RestClient> clients = new EnumMap<>(LlmProvider.class);
    private final Map<LlmProvider, String> models = new EnumMap<>(LlmProvider.class);

    private final Duration CONNECTION_TIMEOUT = Duration.ofSeconds(5);
    private final String DEFAULT_HEADER = "Content-Type";
    private final String DEFAULT_CONTENT_TYPE = "application/json";
    private final String AUTH_HEADER = "Authorization";
    private final String AUTH_HEADER_BEARER = "Bearer ";   // 結尾要有空白：Bearer <key>
    private final double LLM_TEMPERATURE = 0.3;
    private final String CHAT_URI = "/chat/completions";
    private final String RESPONSE_CONTENT= "content";
    private final String PROMPT_TOKEN = "prompt_tokens";
    private final String COMPLETION_TOKEN = "completion_tokens";

    public LlmClient(LlmProperties props) {
        for(LlmProvider p : LlmProvider.values()) {
            LlmProperties.Provider cfg =props.get(p);
            if(cfg == null || cfg.baseUrl() == null || cfg.baseUrl().isEmpty()) {
                log.warn("Base URL of LLM provider is not set, '{}' is not activated", p.name(), p);
                continue;
            }
            boolean needKey = p != LlmProvider.LOCAL;
            if(needKey && (cfg.apiKey() == null || cfg.apiKey().isEmpty())) {
                log.warn("API KEY of LLM provider '{}' is not set, '{}' is not activated", p.name(), p);
                continue;
            }
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(CONNECTION_TIMEOUT);
            factory.setReadTimeout(Duration.ofMillis(cfg.timeoutMs()));
            RestClient.Builder builder = RestClient.builder()
                    .baseUrl(cfg.baseUrl())
                    .requestFactory(factory)
                    .defaultHeader(DEFAULT_HEADER, DEFAULT_CONTENT_TYPE);
            if(needKey) {
                builder.defaultHeader(AUTH_HEADER, AUTH_HEADER_BEARER + cfg.apiKey());
            }
            clients.put(p, builder.build());
            models.put(p, cfg.model());
            log.info("LLM '{}' is activated, model= '{}' .", p.name(), cfg.model());
        }
    }
    public boolean isEnabled(LlmProvider p) {
        return clients.containsKey(p);
    }

    /**
     * @param system 系統提示（角色、規則、輸出格式）
     * @param user   使用者訊息（本次要分析的數據）
     * @param json   是否要求模型只輸出 JSON（response_format=json_object）
     */
    @SuppressWarnings("unchecked")
    public LlmResult chat(LlmProvider p, String system, String user, boolean json){
        RestClient client = clients.get(p);
        if(client == null) {
            throw new LlmServiceException(p + " is not activated, please check your configuration");
        }
        Map<String, Object> body = new HashMap<>();
        body.put("model", models.get(p));
        body.put("temperature", LLM_TEMPERATURE);
        body.put("messages", List.of(   // OpenAI 相容格式欄位名是 messages
                Map.of("role", "system", "content", system),
                Map.of("role", "user", "content",user)));
        if(json) {
            body.put("response_format", Map.of("type", "json_object"));
        }
        long t0 = System.currentTimeMillis();
        try{
            Map<String, Object> res = client.post()
                    .uri(CHAT_URI)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if(res == null || !((res.get("choices"))instanceof List<?> choices)|| choices.isEmpty()) {
                throw new LlmServiceException(p + "Response format is not supported");
            }
            Map<String, Object> msg = (Map<String, Object>) ((Map<String, Object>) choices.get(0)).get("message");
            Map<String, Object> usage = ((Map<String, Object>) res.getOrDefault("usage", Map.of()));
            return new LlmResult(p, models.get(p), (String)msg.get(RESPONSE_CONTENT),
                    toInt(usage.get(PROMPT_TOKEN)),
                    toInt(usage.get(COMPLETION_TOKEN)),
                    System.currentTimeMillis() - t0
                    );
        } catch(RestClientResponseException e){
            log.warn("LLM [{}] HTTP {}: {}", p, e.getStatusCode().value(), e.getResponseBodyAsString());
            throw new LlmServiceException(p + " Response error (HTTP " + e.getStatusCode().value() + ")", e);
        } catch(RestClientException e){
            log.warn("LLM [{}] unable to connect: {}", p, e.getMessage());
            throw new LlmServiceException(p + " unable to connect", e);
        }
    }

    private static Integer toInt(Object o) {
        return o  instanceof Number n ? n.intValue() : null;
    }

}
