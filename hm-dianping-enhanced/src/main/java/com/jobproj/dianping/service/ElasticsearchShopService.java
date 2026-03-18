package com.jobproj.dianping.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobproj.dianping.entity.Shop;
import com.jobproj.dianping.repository.ShopRepository;
import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Slf4j
@Service
@RequiredArgsConstructor
public class ElasticsearchShopService {

    private final RestClient.Builder restClientBuilder;
    private final ObjectMapper objectMapper;
    private final ShopRepository shopRepository;

    @Value("${hm.elasticsearch.enabled:false}")
    private boolean enabled;

    @Value("${hm.elasticsearch.base-url:http://localhost:19200}")
    private String baseUrl;

    @Value("${hm.elasticsearch.shop-index:dp_shop}")
    private String shopIndex;

    private RestClient restClient;
    private volatile boolean indexReady;

    @PostConstruct
    public void init() {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    }

    public void syncShop(Shop shop) {
        if (!enabled || shop == null || shop.getId() == null) {
            return;
        }
        try {
            ensureIndexReady();
            restClient.put()
                    .uri("/" + shopIndex + "/_doc/" + shop.getId())
                    .body(Map.of(
                            "id", shop.getId(),
                            "typeId", shop.getTypeId(),
                            "name", shop.getName(),
                            "address", shop.getAddress(),
                            "updateTime", shop.getUpdateTime() == null ? null : shop.getUpdateTime().toString()
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            log.warn("sync shop to es failed, shopId={}", shop.getId(), e);
        }
    }

    public List<Shop> search(String keyword, int size) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        if (!enabled) {
            return fallbackSearch(keyword, size);
        }
        try {
            ensureIndexReady();
            String response = restClient.post()
                    .uri("/" + shopIndex + "/_search")
                    .body(Map.of(
                            "size", size,
                            "query", Map.of(
                                    "multi_match", Map.of(
                                            "query", keyword,
                                            "fields", List.of("name^2", "address")
                                    )
                            )
                    ))
                    .retrieve()
                    .body(String.class);
            return parseHits(response);
        } catch (Exception e) {
            log.warn("search shop from es failed, fallback to db, keyword={}", keyword, e);
            return fallbackSearch(keyword, size);
        }
    }

    public int reindexAllShops() {
        List<Shop> shops = shopRepository.findAll();
        shops.forEach(this::syncShop);
        return shops.size();
    }

    private void ensureIndexReady() {
        if (indexReady) {
            return;
        }
        try {
            restClient.head().uri("/" + shopIndex).retrieve().toBodilessEntity();
            indexReady = true;
            return;
        } catch (HttpClientErrorException e) {
            HttpStatusCode status = e.getStatusCode();
            if (status.value() != 404) {
                throw e;
            }
        }

        restClient.put()
                .uri("/" + shopIndex)
                .body(Map.of(
                        "mappings", Map.of(
                                "properties", Map.of(
                                        "id", Map.of("type", "long"),
                                        "typeId", Map.of("type", "long"),
                                        "name", Map.of("type", "text"),
                                        "address", Map.of("type", "text"),
                                        "updateTime", Map.of("type", "date")
                                )
                        )
                ))
                .retrieve()
                .toBodilessEntity();
        indexReady = true;
    }

    private List<Shop> parseHits(String response) throws Exception {
        JsonNode root = objectMapper.readTree(response);
        JsonNode hits = root.path("hits").path("hits");
        List<Shop> result = new ArrayList<>();
        for (JsonNode hit : hits) {
            JsonNode source = hit.path("_source");
            Shop shop = objectMapper.treeToValue(source, Shop.class);
            result.add(shop);
        }
        return result;
    }

    private List<Shop> fallbackSearch(String keyword, int size) {
        return shopRepository.findByNameContainingIgnoreCaseOrAddressContainingIgnoreCase(
                keyword,
                keyword,
                PageRequest.of(0, size)
        );
    }
}