package idv.xchris.twstock.fx.client;

import idv.xchris.twstock.fx.dto.FxApiResponse;
import idv.xchris.twstock.fx.dto.FxConversion;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;

/**
 * 呼叫匯率微服務 (Foreign_Exchange/FX_Backend) 的內部 API：/internal/fx/v1
 *
 * 設定 (application.properties / .env)：
 *   fx.api.base-url   = ${FX_API_BASE_URL}     本機 http://localhost:8089，Docker 內 http://fx_api:8089
 *   fx.api.token      = ${FX_INTERNAL_TOKEN}   根目錄共用 .env 的 FX_INTERNAL_TOKEN (與 FX_Backend 相同)
 *   fx.api.timeout-ms = 3000
 * AuthServer 上線後，可把 X-Service-Token 換成 client-credentials 拿到的 Bearer JWT。
 */
@Slf4j
@Component
public class FxClient {

    private static final ParameterizedTypeReference<FxApiResponse<FxConversion>> CONVERSION_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient restClient;

    public FxClient(@Value("${fx.api.base-url}") String baseUrl,
                    @Value("${fx.api.token}") String token,
                    @Value("${fx.api.timeout-ms:3000}") int timeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(timeoutMs));
        factory.setReadTimeout(Duration.ofMillis(timeoutMs));
        if (token == null || token.isBlank()) {
            log.warn("⚠️ fx.api.token (FX_INTERNAL_TOKEN) 未設定，呼叫匯率服務會被拒絕 (401)");
        }
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl + "/internal/fx/v1")
                .requestFactory(factory)
                .defaultHeader("X-Service-Token", token == null ? "" : token)
                .defaultHeader("X-Service-Name", "TWStock")
                .build();
    }

    /**
     * 換算金額
     *
     * @param rateType spot / cash (null = spot)
     * @param side     buy / sell / mid (null = mid)，以銀行角度
     * @param date     用哪一天的匯率 (null = 最新)；當天沒有牌告時匯率服務會用之前最近一天，並標示 fallback
     */
    public FxConversion convert(String from, String to, BigDecimal amount, String rateType, String side, LocalDate date) {
        try {
            FxApiResponse<FxConversion> res = restClient.get()
                    .uri(u -> {
                        u.path("/convert")
                                .queryParam("from", from)
                                .queryParam("to", to)
                                .queryParam("amount", amount.toPlainString());
                        if (rateType != null) u.queryParam("rateType", rateType);
                        if (side != null) u.queryParam("side", side);
                        if (date != null) u.queryParam("date", date.toString());
                        return u.build();
                    })
                    .retrieve()
                    .body(CONVERSION_TYPE);
            if (res == null || res.getData() == null) {
                throw new FxServiceException(502, "匯率服務回應格式錯誤");
            }
            return res.getData();
        } catch (RestClientResponseException e) {
            // 匯率服務回 4xx/5xx 時 body 也是 ApiResponse，取出 message
            String message = extractMessage(e);
            log.warn("⚠️ 匯率服務回應錯誤 [{}]: {}", e.getStatusCode().value(), message);
            throw new FxServiceException(e.getStatusCode().value(), message, e);
        } catch (RestClientException e) {
            log.error("❌ 無法連線匯率服務: {}", e.getMessage());
            throw new FxServiceException(503, "匯率服務暫時無法使用", e);
        }
    }

    /** 最新匯率換算 */
    public FxConversion convert(String from, String to, BigDecimal amount) {
        return convert(from, to, amount, null, null, null);
    }

    private static String extractMessage(RestClientResponseException e) {
        try {
            FxApiResponse<?> body = e.getResponseBodyAs(FxApiResponse.class);
            if (body != null && body.getMessage() != null) {
                return body.getMessage();
            }
        } catch (Exception ignored) {
            // body 不是 JSON
        }
        return "匯率服務錯誤 (HTTP " + e.getStatusCode().value() + ")";
    }
}
