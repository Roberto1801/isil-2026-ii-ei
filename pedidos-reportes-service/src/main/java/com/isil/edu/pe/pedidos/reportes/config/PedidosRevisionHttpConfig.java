package com.isil.edu.pe.pedidos.reportes.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class PedidosRevisionHttpConfig {
  @Bean("pedidosRevisionHttpClient")
  RestClient pedidosRevisionHttpClient(
      @Value("${pedidos.api.base-url}") String url,
      @Value("${pedidos.api.connect-timeout-ms}") long connectTimeout,
      @Value("${pedidos.api.read-timeout-ms}") long readTimeout) {
    var factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(connectTimeout));
    factory.setReadTimeout(Duration.ofMillis(readTimeout));
    return RestClient.builder().baseUrl(url).requestFactory(factory).build();
  }
}
