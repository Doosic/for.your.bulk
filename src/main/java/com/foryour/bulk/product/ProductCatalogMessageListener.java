package com.foryour.bulk.product;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class ProductCatalogMessageListener {

  private static final Logger log = LoggerFactory.getLogger(ProductCatalogMessageListener.class);

  private final ProductCatalogWriter productCatalogWriter;

  public ProductCatalogMessageListener(ProductCatalogWriter productCatalogWriter) {
    this.productCatalogWriter = productCatalogWriter;
  }

  @RabbitListener(queues = ProductCatalogMq.QUEUE)
  public void handle(ProductCatalogCollectionMessage message) {
    if (message == null || message.items() == null || message.items().isEmpty()) {
      return;
    }

    if (ProductCatalogCollectionType.COLLECT_AND_ENRICH.equals(message.type())) {
      productCatalogWriter.collectAndEnrich(message.items());
      log.info("Collected product price history from RabbitMQ. keyword={}, count={}",
          message.keyword(), message.items().size());
      return;
    }

    if (ProductCatalogCollectionType.REGISTER_OFFERS.equals(message.type())) {
      productCatalogWriter.registerOffers(message.items());
      log.info("Registered product offers from RabbitMQ. keyword={}, count={}",
          message.keyword(), message.items().size());
    }
  }
}
