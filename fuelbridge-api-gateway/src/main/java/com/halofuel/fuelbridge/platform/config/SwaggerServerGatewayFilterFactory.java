package com.halofuel.fuelbridge.platform.config;

import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.factory.rewrite.ModifyResponseBodyGatewayFilterFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

@Component
public class SwaggerServerGatewayFilterFactory
        extends AbstractGatewayFilterFactory<SwaggerServerGatewayFilterFactory.Config> {

    private final ModifyResponseBodyGatewayFilterFactory factory;
    private final ObjectMapper objectMapper;

    public SwaggerServerGatewayFilterFactory(
            ModifyResponseBodyGatewayFilterFactory factory,
            ObjectMapper objectMapper) {
        super(Config.class);
        this.factory = factory;
        this.objectMapper = objectMapper;
    }

    @Override
    public GatewayFilter apply(Config config) {
        return factory.apply(
                new ModifyResponseBodyGatewayFilterFactory.Config()
                        .setRewriteFunction(
                                String.class,
                                String.class,
                                (exchange, body) -> {
                                    if (body == null) {
                                        return Mono.empty();
                                    }

                                    try {
                                        var json = objectMapper.readTree(body);

                                        if (json instanceof ObjectNode document
                                                && document.has("openapi")) {

                                            var servers = document.putArray("servers");
                                            servers.addObject()
                                                    .put("url", "/")
                                                    .put("description", "FuelBridge API Gateway");

                                            return Mono.just(
                                                    objectMapper.writeValueAsString(document)
                                            );
                                        }

                                        return Mono.just(body);

                                    } catch (Exception e) {
                                        return Mono.error(e);
                                    }
                                }
                        )
        );
    }

    public static class Config {
    }
}