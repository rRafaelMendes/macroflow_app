package macroflow.integrations.taco;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import macroflow.models.TacoFood;
import macroflow.models.TacoFoodCatalog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TacoApiClientTest {
    private HttpServer server;
    private TacoApiClient client;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/foods.json", exchange -> {
            byte[] body = """
                    {"foods":[{"id":1,"description":"Arroz, integral, cozido","category":"Cereais e derivados"}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.createContext("/foods/1.json", exchange -> {
            byte[] body = """
                    {"id":1,"description":"Arroz, integral, cozido","category":"Cereais e derivados","energy_kcal":124,"protein_g":2.6,"carbohydrate_g":25.8,"lipids_g":null}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.createContext("/foods/999.json", exchange -> {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        server.createContext("/foods/500.json", exchange -> {
            exchange.sendResponseHeaders(503, -1);
            exchange.close();
        });
        server.start();

        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
        client = new TacoApiClient(baseUrl);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void listsFoodsFromCatalog() throws Exception {
        TacoFoodCatalog catalog = client.listFoods();
        assertEquals(1, catalog.foods().size());
        assertEquals("Arroz, integral, cozido", catalog.foods().get(0).description());
    }

    @Test
    void preservesNullForMissingNutrients() throws Exception {
        TacoFood food = client.getFood(1);
        assertEquals(1, food.id());
        assertEquals(new BigDecimal("124"), food.energyKcal());
        assertEquals(new BigDecimal("2.6"), food.proteinGrams());
        assertEquals(new BigDecimal("25.8"), food.carbohydrateGrams());
        assertNull(food.lipidsGrams());
    }

    @Test
    void rejectsNonPositiveFoodId() {
        assertThrows(IllegalArgumentException.class, () -> client.getFood(0));
        assertThrows(IllegalArgumentException.class, () -> client.getFood(-5));
    }

    @Test
    void mapsUpstreamNotFoundTo404() {
        TacoApiClient.TacoApiException exception = assertThrows(
                TacoApiClient.TacoApiException.class,
                () -> client.getFood(999));
        assertEquals(404, exception.getStatusCode());
    }

    @Test
    void mapsUpstreamFailureTo502() {
        TacoApiClient.TacoApiException exception = assertThrows(
                TacoApiClient.TacoApiException.class,
                () -> client.getFood(500));
        assertEquals(502, exception.getStatusCode());
    }
}
