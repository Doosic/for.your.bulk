package com.foryour.bulk.product;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class ProductCatalogWriter {

  private static final int MAX_COLLECTED_RANK = 10;
  private static final int SAMPLE_INTERVAL_HOURS = 6;

  private final JdbcTemplate jdbcTemplate;

  public ProductCatalogWriter(JdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  @Transactional
  public void collectAndEnrich(List<ProductItem> items) {
    LocalDateTime collectedAt = LocalDateTime.now();
    int limit = Math.min(items.size(), MAX_COLLECTED_RANK);
    for (int index = 0; index < limit; index++) {
      ProductItem item = items.get(index);
      if (!"NAVER".equals(item.source()) || item.price() <= 0) {
        continue;
      }

      Long productSq = upsertProduct(item);
      Long offerSq = upsertOffer(productSq, item, index + 1, collectedAt);
      collectPriceIfNeeded(offerSq, item, collectedAt);
    }
  }

  @Transactional
  public void registerOffers(List<ProductItem> items) {
    LocalDateTime collectedAt = LocalDateTime.now();
    for (ProductItem item : items) {
      if (!isSupportedProvider(item.source()) || item.price() <= 0) {
        continue;
      }
      Long productSq = upsertProduct(item);
      upsertOffer(productSq, item, 0, collectedAt);
    }
  }

  private Long upsertProduct(ProductItem item) {
    String productKey = item.source() + ":" + item.providerCode();
    String imageUrl = item.imageSources() == null ? item.imageUrl() : item.imageSources().original();
    return jdbcTemplate.queryForObject(
        """
            INSERT INTO tb_fy_product (
              product_key, name, normalized_name, category_path, image_url, status,
              create_date, modified_date
            )
            VALUES (?, ?, ?, ?, ?, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            ON CONFLICT (product_key)
            DO UPDATE SET
              name = EXCLUDED.name,
              normalized_name = EXCLUDED.normalized_name,
              category_path = EXCLUDED.category_path,
              image_url = EXCLUDED.image_url,
              status = 'ACTIVE',
              modified_date = CURRENT_TIMESTAMP
            RETURNING product_sq
            """,
        Long.class,
        productKey,
        item.name(),
        normalizeName(item.name()),
        categoryPath(item.categories()),
        imageUrl
    );
  }

  private Long upsertOffer(
      Long productSq,
      ProductItem item,
      int rank,
      LocalDateTime collectedAt
  ) {
    return jdbcTemplate.queryForObject(
        """
            INSERT INTO tb_fy_product_offer (
              product_sq, provider, external_product_id, mall_name, product_url,
              price, shipping_fee, total_price, search_rank, status, last_collected_at,
              create_date, modified_date
            )
            VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?, 'ACTIVE', ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            ON CONFLICT (provider, external_product_id)
            DO UPDATE SET
              product_sq = EXCLUDED.product_sq,
              mall_name = EXCLUDED.mall_name,
              product_url = EXCLUDED.product_url,
              price = EXCLUDED.price,
              shipping_fee = EXCLUDED.shipping_fee,
              total_price = EXCLUDED.total_price,
              search_rank = EXCLUDED.search_rank,
              status = 'ACTIVE',
              last_collected_at = EXCLUDED.last_collected_at,
              modified_date = CURRENT_TIMESTAMP
            RETURNING offer_sq
            """,
        Long.class,
        productSq,
        item.source(),
        item.providerCode(),
        item.mallName(),
        item.productUrl(),
        item.price(),
        item.price(),
        rank,
        collectedAt
    );
  }

  private void collectPriceIfNeeded(
      Long offerSq,
      ProductItem item,
      LocalDateTime collectedAt
  ) {
    PriceSnapshot latest = latestPrice(offerSq);
    boolean priceChanged = latest != null && latest.totalPrice() != item.price();
    boolean intervalPassed = latest == null
        || latest.collectedAt().isBefore(collectedAt.minusHours(SAMPLE_INTERVAL_HOURS));
    if (!priceChanged && !intervalPassed) {
      return;
    }

    jdbcTemplate.update(
        """
            INSERT INTO tb_fy_product_price_history (
              offer_sq, price, shipping_fee, total_price, collected_at,
              create_date, modified_date
            )
            VALUES (?, ?, 0, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            """,
        offerSq,
        item.price(),
        item.price(),
        collectedAt
    );
  }

  private PriceSnapshot latestPrice(Long offerSq) {
    List<PriceSnapshot> snapshots = jdbcTemplate.query(
        """
            SELECT total_price, collected_at
            FROM tb_fy_product_price_history
            WHERE offer_sq = ?
            ORDER BY collected_at DESC
            LIMIT 1
            """,
        new PriceSnapshotRowMapper(),
        offerSq
    );
    if (snapshots.isEmpty()) {
      return null;
    }
    return snapshots.getFirst();
  }

  private String normalizeName(String value) {
    return value.toLowerCase(Locale.ROOT)
        .replaceAll("[^\\p{L}\\p{N}]", " ")
        .replaceAll("\\s+", " ")
        .trim();
  }

  private String categoryPath(List<String> categories) {
    if (categories == null || categories.isEmpty()) {
      return "";
    }
    return String.join(" > ", categories);
  }

  private boolean isSupportedProvider(String provider) {
    return StringUtils.hasText(provider)
        && ("NAVER".equals(provider) || "ELEVENST".equals(provider));
  }

  private record PriceSnapshot(long totalPrice, LocalDateTime collectedAt) {
  }

  private static class PriceSnapshotRowMapper implements RowMapper<PriceSnapshot> {

    @Override
    public PriceSnapshot mapRow(ResultSet rs, int rowNum) throws SQLException {
      return new PriceSnapshot(
          rs.getLong("total_price"),
          rs.getTimestamp("collected_at").toLocalDateTime()
      );
    }
  }
}
