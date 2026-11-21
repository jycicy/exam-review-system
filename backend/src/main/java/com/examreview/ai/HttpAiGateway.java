package com.examreview.ai;

import com.examreview.common.BizException;
import com.examreview.common.ErrorCode;
import com.examreview.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class HttpAiGateway implements AiGateway {
    private static final Logger log = LoggerFactory.getLogger(HttpAiGateway.class);
    private final RestClient client;
    private final ObjectMapper objectMapper;

    public HttpAiGateway(AppProperties properties, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(Math.max(1000, properties.ai().timeoutMs()));
        this.client = RestClient.builder()
                .baseUrl(trim(properties.ai().baseUrl()))
                .defaultHeader("X-Internal-Token", properties.ai().token() == null ? "" : properties.ai().token())
                .requestFactory(factory)
                .build();
    }

    @Override
    public AiModels.Status status() {
        try {
            AiModels.Status body = client.get().uri("/internal/status").retrieve().body(AiModels.Status.class);
            return body == null ? AiModels.Status.offline() : body;
        } catch (RuntimeException ex) {
            log.warn("ai status unavailable");
            return AiModels.Status.offline();
        }
    }

    @Override
    public AiModels.ParseResult parse(AiModels.ParseRequest request) {
        return post("/internal/parse", request, AiModels.ParseResult.class);
    }

    @Override
    public AiModels.ExplainResult explain(AiModels.ExplainRequest request) {
        return post("/internal/explain", request, AiModels.ExplainResult.class);
    }

    @Override
    public AiModels.IndexResult index(AiModels.IndexRequest request) {
        return post("/internal/index", request, AiModels.IndexResult.class);
    }

    @Override
    public void deleteIndex(AiModels.DeleteRequest request) {
        post("/internal/delete-index", request, JsonNode.class);
    }

    @Override
    public AiModels.SimilarResult similar(AiModels.SimilarRequest request) {
        return post("/internal/similar", request, AiModels.SimilarResult.class);
    }

    private <T> T post(String path, Object body, Class<T> type) {
        try {
            return client.post().uri(path).body(body).retrieve().body(type);
        } catch (RestClientResponseException ex) {
            throw new BizException(ErrorCode.AI_UNAVAILABLE, readMessage(ex));
        } catch (RuntimeException ex) {
            log.warn("ai call failed path={}", path);
            throw new BizException(ErrorCode.AI_UNAVAILABLE, "智能服务不可用");
        }
    }

    private String readMessage(RestClientResponseException ex) {
        try {
            JsonNode node = objectMapper.readTree(ex.getResponseBodyAsString());
            JsonNode detail = node.get("detail");
            if (detail != null && detail.isObject() && detail.get("message") != null) {
                return detail.get("message").asText();
            }
            if (detail != null && detail.isTextual()) {
                return detail.asText();
            }
        } catch (Exception ignored) {
            return "智能服务返回错误";
        }
        return "智能服务返回错误";
    }

    private static String trim(String value) {
        if (value == null || value.isBlank()) {
            return "http://127.0.0.1:43122";
        }
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
