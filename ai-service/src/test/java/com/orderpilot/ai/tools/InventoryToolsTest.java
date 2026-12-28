package com.orderpilot.ai.tools;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class InventoryToolsTest {

    private MockRestServiceServer server;
    private InventoryTools tools;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        tools = new InventoryTools(builder);
    }

    @Test
    void getProductStockReturnsInventoryBody() {
        server.expect(requestTo("http://inventory-service/stock/5"))
                .andRespond(withSuccess("{\"productId\":5,\"availableQuantity\":8}", MediaType.APPLICATION_JSON));

        assertEquals("{\"productId\":5,\"availableQuantity\":8}", tools.getProductStock(5L));
        server.verify();
    }

    @Test
    void getProductStockReportsServiceUnavailableOnError() {
        server.expect(requestTo("http://inventory-service/stock/5"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertEquals("Inventory service is unavailable.", tools.getProductStock(5L));
        server.verify();
    }
}
