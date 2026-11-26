package macroflow.consumption;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import macroflow.integrations.taco.TacoApiClient;
import macroflow.models.TacoFood;
import macroflow.plans.DietPlanService;

public final class ConsumptionService {
    static final String SOURCE_VERSION = "TACO-4ed-brolesi";

    private final ConsumptionRepository repository;
    private final TacoApiClient tacoApiClient;

    public ConsumptionService() {
        this(new ConsumptionRepository(), new TacoApiClient());
    }

    ConsumptionService(ConsumptionRepository repository, TacoApiClient tacoApiClient) {
        this.repository = repository;
        this.tacoApiClient = tacoApiClient;
    }

    public DailySummary listByDate(UUID accountId, LocalDate consumedOn) throws SQLException {
        if (consumedOn == null) {
            throw new IllegalArgumentException("Data de consumo obrigatória");
        }
        List<Record> records = repository.findRecords(accountId, consumedOn).stream()
                .map(ConsumptionService::toRecord)
                .toList();
        DietPlanService.Nutrients totals = records.isEmpty()
                ? DietPlanService.Nutrients.empty()
                : DietPlanService.sum(records.stream().map(Record::totals).toList());
        return new DailySummary(consumedOn.toString(), records, totals);
    }

    public List<Record> listAll(UUID accountId) throws SQLException {
        return repository.findRecords(accountId, null).stream()
                .map(ConsumptionService::toRecord)
                .toList();
    }

    public Optional<Record> findRecord(UUID accountId, UUID recordId) throws SQLException {
        return repository.findRecord(accountId, recordId).map(ConsumptionService::toRecord);
    }

    public Record createRecord(UUID accountId, LocalDate consumedOn, String mealName) throws SQLException {
        LocalDate validDate = validateDate(consumedOn);
        String validMeal = validateMealName(mealName);
        return toRecord(repository.createRecord(accountId, validDate, validMeal));
    }

    public Optional<Record> updateRecord(
            UUID accountId, UUID recordId, LocalDate consumedOn, String mealName) throws SQLException {
        LocalDate validDate = validateDate(consumedOn);
        String validMeal = validateMealName(mealName);
        if (!repository.updateRecord(accountId, recordId, validDate, validMeal)) {
            return Optional.empty();
        }
        return findRecord(accountId, recordId);
    }

    public boolean deleteRecord(UUID accountId, UUID recordId) throws SQLException {
        return repository.deleteRecord(accountId, recordId);
    }

    public Optional<Record> createFood(
            UUID accountId, UUID recordId, Integer tacoFoodId, BigDecimal quantityG)
            throws SQLException, InterruptedException {
        int validFoodId = validateFoodId(tacoFoodId);
        BigDecimal validQuantity = validateQuantity(quantityG);
        TacoFood tacoFood = getTacoFood(validFoodId);
        String description = truncate(tacoFood.description(), 300);
        Optional<UUID> foodId = repository.createFood(
                accountId,
                recordId,
                tacoFood.id(),
                description,
                SOURCE_VERSION,
                validQuantity,
                tacoFood.energyKcal(),
                tacoFood.proteinGrams(),
                tacoFood.carbohydrateGrams(),
                tacoFood.lipidsGrams());
        return foodId.isEmpty() ? Optional.empty() : findRecord(accountId, recordId);
    }

    public Optional<Record> updateFood(
            UUID accountId, UUID recordId, UUID foodId, BigDecimal quantityG) throws SQLException {
        BigDecimal validQuantity = validateQuantity(quantityG);
        if (!repository.updateFood(accountId, recordId, foodId, validQuantity)) {
            return Optional.empty();
        }
        return findRecord(accountId, recordId);
    }

    public Optional<Record> deleteFood(UUID accountId, UUID recordId, UUID foodId) throws SQLException {
        if (!repository.deleteFood(accountId, recordId, foodId)) {
            return Optional.empty();
        }
        return findRecord(accountId, recordId);
    }

    static Record toRecord(ConsumptionRepository.RecordData data) {
        List<ConsumedFood> foods = data.foods().stream()
                .map(ConsumptionService::toConsumedFood)
                .toList();
        DietPlanService.Nutrients totals = foods.isEmpty()
                ? DietPlanService.Nutrients.empty()
                : DietPlanService.sum(foods.stream().map(ConsumedFood::nutrients).toList());
        return new Record(
                data.id(),
                data.consumedOn().toString(),
                data.mealName(),
                data.createdAt().toString(),
                foods,
                totals);
    }

    private static ConsumedFood toConsumedFood(ConsumptionRepository.ConsumedFoodData food) {
        DietPlanService.Nutrients nutrients = DietPlanService.calculate(
                food.energyKcalPer100g(),
                food.proteinGPer100g(),
                food.carbohydrateGPer100g(),
                food.lipidsGPer100g(),
                food.quantityG());
        return new ConsumedFood(
                food.id(),
                food.tacoFoodId(),
                food.foodDescription(),
                food.sourceVersion(),
                food.quantityG(),
                nutrients);
    }

    private TacoFood getTacoFood(int tacoFoodId) throws InterruptedException {
        try {
            return tacoApiClient.getFood(tacoFoodId);
        } catch (TacoApiClient.TacoApiException exception) {
            throw new DietPlanService.TacoLookupException(exception, exception.getStatusCode());
        } catch (java.io.IOException exception) {
            throw new DietPlanService.TacoLookupException(exception);
        }
    }

    private static LocalDate validateDate(LocalDate consumedOn) {
        if (consumedOn == null) {
            throw new IllegalArgumentException("Data de consumo obrigatória");
        }
        return consumedOn;
    }

    private static String validateMealName(String mealName) {
        if (mealName == null || mealName.isBlank() || mealName.strip().length() > 120) {
            throw new IllegalArgumentException("O nome da refeição deve ter entre 1 e 120 caracteres");
        }
        return mealName.strip();
    }

    private static int validateFoodId(Integer tacoFoodId) {
        if (tacoFoodId == null || tacoFoodId < 1 || tacoFoodId > 999_999) {
            throw new IllegalArgumentException("ID de alimento TACO inválido");
        }
        return tacoFoodId;
    }

    private static BigDecimal validateQuantity(BigDecimal quantityG) {
        if (quantityG == null || quantityG.signum() <= 0
                || quantityG.scale() > 3 || quantityG.precision() > 10) {
            throw new IllegalArgumentException(
                    "A quantidade deve ser positiva, ter até três casas decimais e caber em NUMERIC(10,3)");
        }
        return quantityG;
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return "Alimento TACO";
        }
        String stripped = value.strip();
        return stripped.length() <= maxLength ? stripped : stripped.substring(0, maxLength);
    }

    public record DailySummary(String date, List<Record> records, DietPlanService.Nutrients totals) {
    }

    public record Record(
            UUID id,
            String consumedOn,
            String mealName,
            String createdAt,
            List<ConsumedFood> foods,
            DietPlanService.Nutrients totals) {
    }

    public record ConsumedFood(
            UUID id,
            int tacoFoodId,
            String description,
            String sourceVersion,
            BigDecimal quantityG,
            DietPlanService.Nutrients nutrients) {
    }
}
