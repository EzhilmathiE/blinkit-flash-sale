package com.blinkit.flashsale.catalog.web;

import com.blinkit.flashsale.catalog.service.CatalogQueryService;
import com.blinkit.flashsale.catalog.web.dto.StoreProductsResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stores")
public class CatalogController {

    private final CatalogQueryService catalogQueryService;

    public CatalogController(CatalogQueryService catalogQueryService) {
        this.catalogQueryService = catalogQueryService;
    }

    @GetMapping("/{storeId}/products")
    public StoreProductsResponse getStoreProducts(@PathVariable("storeId") String storeId) {
        return catalogQueryService.getStoreProducts(storeId);
    }
}