package com.orderpilot.ai.tools;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CatalogToolsTest {

    private MockRestServiceServer server;
    private CatalogTools tools;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        tools = new CatalogTools(builder);
    }

    @Test
    void listProductsReturnsCatalogBody() {
        server.expect(requestTo("http://catalog-service/products"))
                .andRespond(withSuccess("[{\"id\":1,\"name\":\"Mouse\"}]", MediaType.APPLICATION_JSON));

        String result = tools.listProducts();

        assertEquals("[{\"id\":1,\"name\":\"Mouse\"}]", result);
        server.verify();
    }

    @Test
    void listProductsHandlesEmptyCatalog() {
        server.expect(requestTo("http://catalog-service/products"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertEquals("No products found.", tools.listProducts());
        server.verify();
    }

    @Test
    void listProductsTruncatesVeryLargeResponses() {
        String longBody = "x".repeat(5000);
        server.expect(requestTo("http://catalog-service/products"))
                .andRespond(withSuccess(longBody, MediaType.APPLICATION_JSON));

        String result = tools.listProducts();

        assertEquals(4003, result.length());
        assertTrue(result.endsWith("..."));
    }

    @Test
    void listProductsReportsServiceUnavailableOnError() {
        server.expect(requestTo("http://catalog-service/products"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertEquals("Catalog service is unavailable.", tools.listProducts());
        server.verify();
    }

    @Test
    void getProductReturnsProductBody() {
        server.expect(requestTo("http://catalog-service/products/7"))
                .andRespond(withSuccess("{\"id\":7,\"name\":\"Keyboard\"}", MediaType.APPLICATION_JSON));

        assertEquals("{\"id\":7,\"name\":\"Keyboard\"}", tools.getProduct(7L));
        server.verify();
    }

    @Test
    void getProductReportsNotFound() {
        server.expect(requestTo("http://catalog-service/products/7"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertEquals("Product 7 was not found.", tools.getProduct(7L));
        server.verify();
    }

    @Test
    void getProductReportsServiceUnavailableOnServerError() {
        server.expect(requestTo("http://catalog-service/products/7"))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertEquals("Catalog service is unavailable.", tools.getProduct(7L));
        server.verify();
    }
}
