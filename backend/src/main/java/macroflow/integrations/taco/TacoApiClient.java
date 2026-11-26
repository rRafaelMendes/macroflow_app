package macroflow.integrations.taco;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import macroflow.models.TacoFood;
import macroflow.models.TacoFoodCatalog;

public final class TacoApiClient {
    private static final String API_BASE = "https://brolesi.github.io/taco/";

    private final String apiBase;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public TacoApiClient() {
        this(API_BASE);
    }

    public TacoApiClient(String apiBase) {
        if (apiBase == null || apiBase.isBlank()) {
            throw new IllegalArgumentException("URL base da API TACO é obrigatória");
        }
        this.apiBase = apiBase.endsWith("/") ? apiBase : apiBase + "/";
        httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    public TacoFoodCatalog listFoods() throws IOException, InterruptedException {
        return get("foods.json", TacoFoodCatalog.class);
    }

    public TacoFood getFood(int foodId) throws IOException, InterruptedException {
        if (foodId <= 0) {
            throw new IllegalArgumentException("O ID do alimento deve ser positivo");
        }
        return get("foods/" + foodId + ".json", TacoFood.class);
    }

    private <T> T get(String resourcePath, Class<T> responseType) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(apiBase + resourcePath))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 404) {
            throw new TacoApiException(404, "Alimento não encontrado na API TACO");
        }
        if (response.statusCode() != 200) {
            throw new TacoApiException(502, "A API TACO retornou HTTP " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), responseType);
    }

    public static final class TacoApiException extends IOException {
        private final int statusCode;

        public TacoApiException(int statusCode, String message) {
            super(message);
            this.statusCode = statusCode;
        }

        public int getStatusCode() {
            return statusCode;
        }
    }
}