package com.foryour.bulk;

import com.foryour.bulk.product.ImageSources;
import com.foryour.bulk.product.ProductCatalogCollectionMessage;
import com.foryour.bulk.product.ProductCatalogMq;
import com.foryour.bulk.product.ProductItem;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.support.converter.DefaultJacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@EnableRabbit
@Configuration
public class RabbitMqConfig {

  @Bean
  public DirectExchange productCatalogExchange() {
    return new DirectExchange(ProductCatalogMq.EXCHANGE, true, false);
  }

  @Bean
  public Queue productCatalogQueue() {
    return new Queue(ProductCatalogMq.QUEUE, true);
  }

  @Bean
  public Binding productCatalogBinding(
      Queue productCatalogQueue,
      DirectExchange productCatalogExchange
  ) {
    return BindingBuilder
        .bind(productCatalogQueue)
        .to(productCatalogExchange)
        .with(ProductCatalogMq.ROUTING_KEY);
  }

  @Bean
  public MessageConverter messageConverter() {
    JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
    DefaultJacksonJavaTypeMapper typeMapper = new DefaultJacksonJavaTypeMapper();
    Map<String, Class<?>> mappings = new HashMap<>();
    mappings.put(
        "com.foryour.delivery.client.product.ProductCatalogCollectionMessage",
        ProductCatalogCollectionMessage.class
    );
    mappings.put(
        "com.foryour.delivery.client.product.ProductModels$ProductItem",
        ProductItem.class
    );
    mappings.put(
        "com.foryour.delivery.client.product.ProductModels$ImageSources",
        ImageSources.class
    );
    typeMapper.setIdClassMapping(mappings);
    typeMapper.addTrustedPackages("com.foryour.delivery.client.product", "com.foryour.bulk.product");
    converter.setJavaTypeMapper(typeMapper);
    return converter;
  }
}
