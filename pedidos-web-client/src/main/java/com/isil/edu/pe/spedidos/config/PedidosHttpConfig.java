package com.isil.edu.pe.spedidos.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class PedidosHttpConfig {

  @Bean("pedidosGatewayClient")
  RestClient pedidosGatewayClient(@Value("${services.gateway.base-url}") String url,
      @Value("${services.gateway.connect-timeout-ms:2000}") long connectTimeout,
      @Value("${services.gateway.read-timeout-ms:7000}") long readTimeout) {
    var factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(connectTimeout));
    factory.setReadTimeout(Duration.ofMillis(readTimeout));
    return RestClient.builder().baseUrl(url).requestFactory(factory).build();
  }

}
