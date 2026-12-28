package com.orderpilot.order.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OrderExpiryRabbitConfig {

    public static final String EXCHANGE = "order.expiry.exchange";
    public static final String DELAY_QUEUE = "order.expiry.delay";
    public static final String PROCESS_QUEUE = "order.expiry.process";
    public static final String DELAY_ROUTING_KEY = "order.expiry.delay";
    public static final String PROCESS_ROUTING_KEY = "order.expiry.process";

    @Bean
    DirectExchange orderExpiryExchange() {
        return ExchangeBuilder.directExchange(EXCHANGE).durable(true).build();
    }

    @Bean
    Queue orderExpiryProcessQueue() {
        return QueueBuilder.durable(PROCESS_QUEUE).build();
    }

    @Bean
    Queue orderExpiryDelayQueue() {
        return QueueBuilder.durable(DELAY_QUEUE)
                .withArgument("x-dead-letter-exchange", EXCHANGE)
                .withArgument("x-dead-letter-routing-key", PROCESS_ROUTING_KEY)
                .build();
    }

    @Bean
    Binding orderExpiryProcessBinding(@Qualifier("orderExpiryProcessQueue") Queue queue,
                                      @Qualifier("orderExpiryExchange") DirectExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(PROCESS_ROUTING_KEY);
    }

    @Bean
    Binding orderExpiryDelayBinding(@Qualifier("orderExpiryDelayQueue") Queue queue,
                                    @Qualifier("orderExpiryExchange") DirectExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(DELAY_ROUTING_KEY);
    }
}