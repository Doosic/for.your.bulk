package com.foryour.bulk.product;

import java.time.LocalDateTime;
import java.util.List;

public record ProductCatalogCollectionMessage(
    ProductCatalogCollectionType type,
    String keyword,
    List<ProductItem> items,
    LocalDateTime requestedAt
) {
}
