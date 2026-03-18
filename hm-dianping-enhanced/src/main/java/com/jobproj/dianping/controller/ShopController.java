package com.jobproj.dianping.controller;

import com.jobproj.dianping.common.api.ApiResponse;
import com.jobproj.dianping.entity.Shop;
import com.jobproj.dianping.service.ShopService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/shop")
@RequiredArgsConstructor
public class ShopController {

    private final ShopService shopService;

    @GetMapping("/{id}")
    public ApiResponse<Shop> getShop(@PathVariable Long id,
                                     @RequestParam(defaultValue = "auto") String strategy) {
        Shop shop = switch (strategy.toLowerCase()) {
            case "mutex" -> shopService.getShopByIdWithMutex(id);
            case "logical" -> shopService.getShopByIdWithLogicalExpire(id);
            case "pass" -> shopService.getShopById(id);
            default -> shopService.getShopByIdAuto(id);
        };
        return ApiResponse.ok(shop);
    }

    @GetMapping("/search")
    public ApiResponse<List<Shop>> searchShops(@RequestParam String keyword,
                                               @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(shopService.searchShops(keyword, size));
    }

    @PostMapping("/reindex")
    public ApiResponse<Map<String, Integer>> reindexShops() {
        return ApiResponse.ok(Map.of("reindexedCount", shopService.reindexAllShops()));
    }

    @PostMapping
    public ApiResponse<Shop> saveShop(@RequestBody Shop shop) {
        return ApiResponse.ok(shopService.saveShop(shop));
    }

    @PutMapping("/{id}")
    public ApiResponse<Shop> updateShop(@PathVariable Long id, @RequestBody Shop shop) {
        return ApiResponse.ok(shopService.updateShop(id, shop));
    }

    @PostMapping("/{id}/preheat")
    public ApiResponse<Shop> preheatShop(@PathVariable Long id) {
        return ApiResponse.ok(shopService.preheatShopCache(id));
    }
}