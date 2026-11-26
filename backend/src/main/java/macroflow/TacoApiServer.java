package macroflow;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import macroflow.auth.Account;
import macroflow.auth.AccountService;
import macroflow.consumption.ConsumptionService;
import macroflow.integrations.taco.TacoApiClient;
import macroflow.plans.DietPlanService;

public final class TacoApiServer {
    private static final System.Logger LOGGER = System.getLogger(TacoApiServer.class.getName());
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final TacoApiClient TACO_API_CLIENT = new TacoApiClient();
    private static final AccountService ACCOUNT_SERVICE = new AccountService();
    private static final DietPlanService DIET_PLAN_SERVICE = new DietPlanService();
    private static final ConsumptionService CONSUMPTION_SERVICE = new ConsumptionService();
    private static final int MAX_REQUEST_BYTES = 32_768;
    private static final String SESSION_COOKIE = "macroflow_session";
    private static final boolean COOKIE_SECURE = cookieSecureSetting();

    private TacoApiServer() {
    }

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", TacoApiServer::handle);
        server.start();
        System.out.printf("Macroflow disponível em http://127.0.0.1:%d%n", port);
    }

    private static void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        try {
            if ("/api/accounts".equals(path)) {
                if (!"POST".equals(method)) {
                    methodNotAllowed(exchange, "POST");
                    return;
                }
                CredentialsRequest request = readCredentials(exchange);
                Account account = ACCOUNT_SERVICE.register(request.email, request.password);
                sendJson(exchange, 201, account);
                return;
            }
            if ("/api/accounts/current".equals(path)) {
                if (!"DELETE".equals(method)) {
                    methodNotAllowed(exchange, "DELETE");
                    return;
                }
                Account account = requireAccount(exchange);
                if (account == null) {
                    return;
                }
                DeleteAccountRequest request = readJson(exchange, DeleteAccountRequest.class);
                if (!Boolean.TRUE.equals(request.confirm)) {
                    sendError(exchange, 400, "Confirmação explícita obrigatória para excluir a conta");
                    return;
                }
                ACCOUNT_SERVICE.deleteAccount(account.id());
                clearSessionCookie(exchange);
                sendNoContent(exchange);
                return;
            }
            if ("/api/sessions".equals(path)) {
                if (!"POST".equals(method)) {
                    methodNotAllowed(exchange, "POST");
                    return;
                }
                CredentialsRequest request = readCredentials(exchange);
                AccountService.LoginResult result = ACCOUNT_SERVICE.login(request.email, request.password);
                exchange.getResponseHeaders().add("Set-Cookie", sessionCookie(result.token()));
                sendJson(exchange, 200, result.account());
                return;
            }
            if ("/api/session".equals(path)) {
                if (!"GET".equals(method)) {
                    methodNotAllowed(exchange, "GET");
                    return;
                }
                Optional<Account> account = ACCOUNT_SERVICE.findCurrentAccount(sessionToken(exchange));
                if (account.isEmpty()) {
                    clearSessionCookie(exchange);
                    sendError(exchange, 401, "Autenticação necessária");
                    return;
                }
                sendJson(exchange, 200, account.get());
                return;
            }
            if ("/api/sessions/current".equals(path)) {
                if (!"DELETE".equals(method)) {
                    methodNotAllowed(exchange, "DELETE");
                    return;
                }
                ACCOUNT_SERVICE.logout(sessionToken(exchange));
                clearSessionCookie(exchange);
                sendNoContent(exchange);
                return;
            }
            if (path.equals("/api/plans") || path.startsWith("/api/plans/")) {
                handlePlans(exchange, method, path);
                return;
            }
            if (path.equals("/api/consumption") || path.startsWith("/api/consumption/")) {
                handleConsumption(exchange, method, path);
                return;
            }
            if ("/".equals(path) || "/index.html".equals(path)) {
                if (!"GET".equals(method)) {
                    methodNotAllowed(exchange, "GET");
                    return;
                }
                serveFile(exchange, Path.of("frontend", "index.html"), "text/html; charset=utf-8");
                return;
            }
            if ("/css/taco-calculator.css".equals(path)) {
                if (!"GET".equals(method)) {
                    methodNotAllowed(exchange, "GET");
                    return;
                }
                serveFile(exchange, Path.of("frontend", "css", "taco-calculator.css"), "text/css; charset=utf-8");
                return;
            }
            if ("/js/taco-calculator.js".equals(path)) {
                if (!"GET".equals(method)) {
                    methodNotAllowed(exchange, "GET");
                    return;
                }
                serveFile(exchange, Path.of("frontend", "js", "taco-calculator.js"), "text/javascript; charset=utf-8");
                return;
            }
            if ("/api/health".equals(path)) {
                if (!"GET".equals(method)) {
                    methodNotAllowed(exchange, "GET");
                    return;
                }
                sendJson(exchange, 200, Map.of("status", "ok"));
                return;
            }
            if ("/api/foods".equals(path)) {
                if (!"GET".equals(method)) {
                    methodNotAllowed(exchange, "GET");
                    return;
                }
                proxyJson(exchange, TACO_API_CLIENT::listFoods);
                return;
            }
            if (path.startsWith("/api/foods/")) {
                if (!"GET".equals(method)) {
                    methodNotAllowed(exchange, "GET");
                    return;
                }
                String id = path.substring("/api/foods/".length());
                if (!id.matches("[1-9][0-9]{0,5}")) {
                    sendError(exchange, 400, "ID de alimento inválido");
                    return;
                }
                int foodId = Integer.parseInt(id);
                proxyJson(exchange, () -> TACO_API_CLIENT.getFood(foodId));
                return;
            }

            sendError(exchange, 404, "Rota não encontrada");
        } catch (JsonProcessingException exception) {
            LOGGER.log(System.Logger.Level.WARNING, "Corpo JSON inválido na requisição", exception);
            sendError(exchange, 400, "Corpo JSON inválido");
        } catch (PayloadTooLargeException exception) {
            sendError(exchange, 413, "Corpo da requisição excede o limite permitido");
        } catch (AccountService.AccountAlreadyExistsException exception) {
            sendError(exchange, 409, "Já existe uma conta com este e-mail");
        } catch (AccountService.AuthenticationException exception) {
            sendError(exchange, 401, "E-mail ou senha inválidos");
        } catch (DietPlanService.TacoLookupException exception) {
            LOGGER.log(System.Logger.Level.WARNING, "Falha ao carregar dados TACO para o plano", exception);
            int status = exception.getStatusCode() == 404 ? 400 : 502;
            String message = status == 400
                    ? "Alimento não encontrado na fonte TACO"
                    : "Não foi possível consultar os dados nutricionais TACO";
            sendError(exchange, status, message);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOGGER.log(System.Logger.Level.WARNING, "Operação de plano interrompida", exception);
            sendError(exchange, 502, "Consulta à fonte TACO interrompida");
        } catch (IllegalArgumentException exception) {
            sendError(exchange, 400, exception.getMessage());
        } catch (IOException exception) {
            LOGGER.log(System.Logger.Level.WARNING, "Falha de comunicação com a fonte TACO", exception);
            sendError(exchange, 502, "Não foi possível consultar os dados nutricionais TACO");
        } catch (SQLException exception) {
            LOGGER.log(System.Logger.Level.ERROR, "Falha na operação de conta ou plano", exception);
            sendError(exchange, 503, "Serviço temporariamente indisponível");
        }
    }

    private static void handlePlans(HttpExchange exchange, String method, String path)
            throws IOException, SQLException, InterruptedException {
        Account account = requireAccount(exchange);
        if (account == null) {
            return;
        }

        String[] parts = path.split("/");
        if (parts.length == 3 && "plans".equals(parts[2])) {
            if ("GET".equals(method)) {
                sendJson(exchange, 200, DIET_PLAN_SERVICE.listPlans(account.id()));
            } else if ("POST".equals(method)) {
                PlanNameRequest request = readJson(exchange, PlanNameRequest.class);
                sendJson(exchange, 201, DIET_PLAN_SERVICE.createPlan(account.id(), request.name));
            } else {
                methodNotAllowed(exchange, "GET, POST");
            }
            return;
        }

        if (parts.length < 4 || !"plans".equals(parts[2])) {
            sendError(exchange, 404, "Rota não encontrada");
            return;
        }
        UUID planId = parseUuid(parts[3]);

        if (parts.length == 4) {
            if ("GET".equals(method)) {
                sendPlanOrNotFound(exchange, DIET_PLAN_SERVICE.findPlan(account.id(), planId));
            } else if ("PUT".equals(method)) {
                PlanNameRequest request = readJson(exchange, PlanNameRequest.class);
                sendPlanOrNotFound(exchange, DIET_PLAN_SERVICE.updatePlan(account.id(), planId, request.name));
            } else if ("DELETE".equals(method)) {
                if (!DIET_PLAN_SERVICE.deletePlan(account.id(), planId)) {
                    sendError(exchange, 404, "Plano não encontrado");
                } else {
                    sendNoContent(exchange);
                }
            } else {
                methodNotAllowed(exchange, "GET, PUT, DELETE");
            }
            return;
        }

        if (parts.length == 5 && "meals".equals(parts[4])) {
            if (!"POST".equals(method)) {
                methodNotAllowed(exchange, "POST");
                return;
            }
            MealRequest request = readJson(exchange, MealRequest.class);
            sendPlanOrNotFound(exchange, DIET_PLAN_SERVICE.createMeal(
                    account.id(), planId, request.name, request.displayOrder));
            return;
        }

        if (parts.length < 6 || !"meals".equals(parts[4])) {
            sendError(exchange, 404, "Rota não encontrada");
            return;
        }
        UUID mealId = parseUuid(parts[5]);
        if (parts.length == 6) {
            if ("PUT".equals(method)) {
                MealRequest request = readJson(exchange, MealRequest.class);
                sendPlanOrNotFound(exchange, DIET_PLAN_SERVICE.updateMeal(
                        account.id(), planId, mealId, request.name, request.displayOrder));
            } else if ("DELETE".equals(method)) {
                sendPlanOrNotFound(exchange, DIET_PLAN_SERVICE.deleteMeal(account.id(), planId, mealId));
            } else {
                methodNotAllowed(exchange, "PUT, DELETE");
            }
            return;
        }

        if (parts.length == 7 && "foods".equals(parts[6])) {
            if (!"POST".equals(method)) {
                methodNotAllowed(exchange, "POST");
                return;
            }
            FoodRequest request = readJson(exchange, FoodRequest.class);
            sendPlanOrNotFound(exchange, DIET_PLAN_SERVICE.createFood(
                    account.id(), planId, mealId, request.tacoFoodId, request.quantityG));
            return;
        }

        if (parts.length != 8 || !"foods".equals(parts[6])) {
            sendError(exchange, 404, "Rota não encontrada");
            return;
        }
        UUID foodId = parseUuid(parts[7]);
        if ("PUT".equals(method)) {
            FoodQuantityRequest request = readJson(exchange, FoodQuantityRequest.class);
            sendPlanOrNotFound(exchange, DIET_PLAN_SERVICE.updateFood(
                    account.id(), planId, mealId, foodId, request.quantityG));
        } else if ("DELETE".equals(method)) {
            sendPlanOrNotFound(exchange, DIET_PLAN_SERVICE.deleteFood(account.id(), planId, mealId, foodId));
        } else {
            methodNotAllowed(exchange, "PUT, DELETE");
        }
    }

    private static void handleConsumption(HttpExchange exchange, String method, String path)
            throws IOException, SQLException, InterruptedException {
        Account account = requireAccount(exchange);
        if (account == null) {
            return;
        }

        String[] parts = path.split("/");
        if (parts.length == 3 && "consumption".equals(parts[2])) {
            if ("GET".equals(method)) {
                String dateParam = queryParam(exchange, "date");
                if (dateParam != null) {
                    sendJson(exchange, 200, CONSUMPTION_SERVICE.listByDate(account.id(), parseDate(dateParam)));
                } else {
                    sendJson(exchange, 200, CONSUMPTION_SERVICE.listAll(account.id()));
                }
            } else if ("POST".equals(method)) {
                ConsumptionRecordRequest request = readJson(exchange, ConsumptionRecordRequest.class);
                sendJson(exchange, 201, CONSUMPTION_SERVICE.createRecord(
                        account.id(), parseDate(request.consumedOn), request.mealName));
            } else {
                methodNotAllowed(exchange, "GET, POST");
            }
            return;
        }

        if (parts.length < 4 || !"consumption".equals(parts[2])) {
            sendError(exchange, 404, "Rota não encontrada");
            return;
        }
        UUID recordId = parseUuid(parts[3]);

        if (parts.length == 4) {
            if ("GET".equals(method)) {
                sendConsumptionOrNotFound(exchange, CONSUMPTION_SERVICE.findRecord(account.id(), recordId));
            } else if ("PUT".equals(method)) {
                ConsumptionRecordRequest request = readJson(exchange, ConsumptionRecordRequest.class);
                sendConsumptionOrNotFound(exchange, CONSUMPTION_SERVICE.updateRecord(
                        account.id(), recordId, parseDate(request.consumedOn), request.mealName));
            } else if ("DELETE".equals(method)) {
                if (!CONSUMPTION_SERVICE.deleteRecord(account.id(), recordId)) {
                    sendError(exchange, 404, "Registro de consumo não encontrado");
                } else {
                    sendNoContent(exchange);
                }
            } else {
                methodNotAllowed(exchange, "GET, PUT, DELETE");
            }
            return;
        }

        if (parts.length == 5 && "foods".equals(parts[4])) {
            if (!"POST".equals(method)) {
                methodNotAllowed(exchange, "POST");
                return;
            }
            FoodRequest request = readJson(exchange, FoodRequest.class);
            Optional<ConsumptionService.Record> updated = CONSUMPTION_SERVICE.createFood(
                    account.id(), recordId, request.tacoFoodId, request.quantityG);
            if (updated.isEmpty()) {
                sendError(exchange, 404, "Registro de consumo não encontrado");
            } else {
                sendJson(exchange, 201, updated.get());
            }
            return;
        }

        if (parts.length != 6 || !"foods".equals(parts[4])) {
            sendError(exchange, 404, "Rota não encontrada");
            return;
        }
        UUID foodId = parseUuid(parts[5]);
        if ("PUT".equals(method)) {
            FoodQuantityRequest request = readJson(exchange, FoodQuantityRequest.class);
            sendConsumptionOrNotFound(exchange, CONSUMPTION_SERVICE.updateFood(
                    account.id(), recordId, foodId, request.quantityG));
        } else if ("DELETE".equals(method)) {
            sendConsumptionOrNotFound(exchange, CONSUMPTION_SERVICE.deleteFood(
                    account.id(), recordId, foodId));
        } else {
            methodNotAllowed(exchange, "PUT, DELETE");
        }
    }

    private static void sendConsumptionOrNotFound(
            HttpExchange exchange, Optional<ConsumptionService.Record> record) throws IOException {
        if (record.isEmpty()) {
            sendError(exchange, 404, "Registro de consumo ou alimento não encontrado");
            return;
        }
        sendJson(exchange, 200, record.get());
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Data de consumo obrigatória (use AAAA-MM-DD)");
        }
        try {
            return LocalDate.parse(value.strip());
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Data de consumo inválida (use AAAA-MM-DD)");
        }
    }

    private static String queryParam(HttpExchange exchange, String key) {
        String rawQuery = exchange.getRequestURI().getRawQuery();
        if (rawQuery == null || rawQuery.isBlank()) {
            return null;
        }
        for (String pair : rawQuery.split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length == 2 && key.equals(parts[0])) {
                return parts[1];
            }
        }
        return null;
    }

    private static Account requireAccount(HttpExchange exchange) throws SQLException, IOException {
        Optional<Account> account = ACCOUNT_SERVICE.findCurrentAccount(sessionToken(exchange));
        if (account.isEmpty()) {
            clearSessionCookie(exchange);
            sendError(exchange, 401, "Autenticação necessária");
            return null;
        }
        return account.get();
    }

    private static <T> void sendPlanOrNotFound(HttpExchange exchange, Optional<T> plan) throws IOException {
        if (plan.isEmpty()) {
            sendError(exchange, 404, "Plano, refeição ou alimento não encontrado");
            return;
        }
        sendJson(exchange, 200, plan.get());
    }

    private static UUID parseUuid(String value) {
        try {
            UUID uuid = UUID.fromString(value);
            if (!uuid.toString().equals(value)) {
                throw new IllegalArgumentException("Identificador inválido");
            }
            return uuid;
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Identificador inválido");
        }
    }

    private static <T> T readJson(HttpExchange exchange, Class<T> type) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null
                || !"application/json".equalsIgnoreCase(contentType.split(";", 2)[0].strip())) {
            throw new IllegalArgumentException("Content-Type deve ser application/json");
        }
        byte[] body = exchange.getRequestBody().readNBytes(MAX_REQUEST_BYTES + 1);
        if (body.length > MAX_REQUEST_BYTES) {
            throw new PayloadTooLargeException();
        }
        T request = OBJECT_MAPPER.readValue(body, type);
        if (request == null) {
            throw new IllegalArgumentException("Corpo JSON obrigatório");
        }
        return request;
    }

    private static CredentialsRequest readCredentials(HttpExchange exchange) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null
                || !"application/json".equalsIgnoreCase(contentType.split(";", 2)[0].strip())) {
            throw new IllegalArgumentException("Content-Type deve ser application/json");
        }

        byte[] body = exchange.getRequestBody().readNBytes(MAX_REQUEST_BYTES + 1);
        if (body.length > MAX_REQUEST_BYTES) {
            throw new PayloadTooLargeException();
        }
        CredentialsRequest request = OBJECT_MAPPER.readValue(body, CredentialsRequest.class);
        if (request.email == null || request.password == null) {
            throw new IllegalArgumentException("Informe e-mail e senha");
        }
        return request;
    }

    private static String sessionToken(HttpExchange exchange) {
        String cookieHeader = exchange.getRequestHeaders().getFirst("Cookie");
        if (cookieHeader == null) {
            return null;
        }

        String token = null;
        for (String cookie : cookieHeader.split(";")) {
            String[] parts = cookie.strip().split("=", 2);
            if (parts.length == 2 && SESSION_COOKIE.equals(parts[0])) {
                if (token != null) {
                    return null;
                }
                token = parts[1];
            }
        }
        return token;
    }

    private static String sessionCookie(String token) {
        return SESSION_COOKIE + "=" + token + "; Path=/; Max-Age="
                + AccountService.SESSION_TTL.toSeconds() + "; HttpOnly; SameSite=Strict"
                + (COOKIE_SECURE ? "; Secure" : "");
    }

    private static void clearSessionCookie(HttpExchange exchange) {
        exchange.getResponseHeaders().add(
                "Set-Cookie",
                SESSION_COOKIE + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict"
                        + (COOKIE_SECURE ? "; Secure" : ""));
    }

    private static boolean cookieSecureSetting() {
        String value = System.getenv().getOrDefault("COOKIE_SECURE", "false").toLowerCase(Locale.ROOT);
        if (!"true".equals(value) && !"false".equals(value)) {
            throw new IllegalStateException("COOKIE_SECURE deve ser true ou false");
        }
        return Boolean.parseBoolean(value);
    }

    private static void serveFile(HttpExchange exchange, Path path, String contentType) throws IOException {
        if (!Files.isRegularFile(path)) {
            send(exchange, 404, "text/plain; charset=utf-8", "Arquivo não encontrado");
            return;
        }
        byte[] body = Files.readAllBytes(path);
        send(exchange, 200, contentType, body);
    }

    private static void proxyJson(HttpExchange exchange, JsonRequest request) throws IOException {
        try {
            byte[] body = OBJECT_MAPPER.writeValueAsBytes(request.execute());
            send(exchange, 200, "application/json; charset=utf-8", body);
        } catch (TacoApiClient.TacoApiException exception) {
            int status = exception.getStatusCode();
            LOGGER.log(System.Logger.Level.WARNING, "Falha da API TACO: {0}", exception.getMessage());
            String message = status == 404 ? "Alimento não encontrado na fonte TACO" : "Fonte TACO indisponível";
            sendJson(exchange, status, Map.of("error", message));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOGGER.log(System.Logger.Level.WARNING, "Consulta à API TACO interrompida", exception);
            sendError(exchange, 502, "Consulta à fonte TACO interrompida");
        } catch (IOException exception) {
            LOGGER.log(System.Logger.Level.WARNING, "Falha ao consultar ou serializar resposta TACO", exception);
            sendError(exchange, 502, "Não foi possível consultar a fonte TACO");
        }
    }

    private static void methodNotAllowed(HttpExchange exchange, String allowedMethod) throws IOException {
        exchange.getResponseHeaders().set("Allow", allowedMethod);
        sendError(exchange, 405, "Método não permitido");
    }

    private static void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        try {
            send(exchange, status, "application/json; charset=utf-8", OBJECT_MAPPER.writeValueAsBytes(body));
        } catch (JsonProcessingException exception) {
            LOGGER.log(System.Logger.Level.ERROR, "Falha ao serializar resposta HTTP", exception);
            send(exchange, 500, "application/json; charset=utf-8", "{\"error\":\"Falha ao gerar resposta\"}");
        }
    }

    private static void sendError(HttpExchange exchange, int status, String message) throws IOException {
        sendJson(exchange, status, Map.of("error", message));
    }

    private static void sendNoContent(HttpExchange exchange) throws IOException {
        setCommonHeaders(exchange, "application/json; charset=utf-8");
        exchange.sendResponseHeaders(204, -1);
        exchange.close();
    }

    private static void send(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        send(exchange, status, contentType, body.getBytes(StandardCharsets.UTF_8));
    }

    private static void send(HttpExchange exchange, int status, String contentType, byte[] body) throws IOException {
        setCommonHeaders(exchange, contentType);
        exchange.sendResponseHeaders(status, body.length);
        try (var responseBody = exchange.getResponseBody()) {
            responseBody.write(body);
        }
    }

    private static void setCommonHeaders(HttpExchange exchange, String contentType) {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
    }

    @FunctionalInterface
    private interface JsonRequest {
        Object execute() throws IOException, InterruptedException;
    }

    public static final class CredentialsRequest {
        public String email;
        public String password;

        public CredentialsRequest() {
        }
    }

    public static final class PlanNameRequest {
        public String name;

        public PlanNameRequest() {
        }
    }

    public static final class MealRequest {
        public String name;
        public Integer displayOrder;

        public MealRequest() {
        }
    }

    public static final class FoodRequest {
        public Integer tacoFoodId;
        public BigDecimal quantityG;

        public FoodRequest() {
        }
    }

    public static final class FoodQuantityRequest {
        public BigDecimal quantityG;

        public FoodQuantityRequest() {
        }
    }

    public static final class ConsumptionRecordRequest {
        public String consumedOn;
        public String mealName;

        public ConsumptionRecordRequest() {
        }
    }

    public static final class DeleteAccountRequest {
        public Boolean confirm;

        public DeleteAccountRequest() {
        }
    }

    private static final class PayloadTooLargeException extends RuntimeException {
    }
}
