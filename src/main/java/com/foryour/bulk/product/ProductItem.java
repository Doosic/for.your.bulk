package com.foryour.bulk.product;

import java.util.List;

public record ProductItem(
    String productSq,
    String name,
    long price,
    String mallName,
    String source,
    String imageUrl,
    String productUrl,
    String providerCode,
    List<String> categories,
    ImageSources imageSources
) {
}
