package macroflow.plans;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import macroflow.integrations.taco.TacoApiClient;
import macroflow.models.TacoFood;

public final class DietPlanService {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final DietPlanRepository repository;
    private final TacoApiClient tacoApiClient;

    public DietPlanService() {
        this(new DietPlanRepository(), new TacoApiClient());
    }

    DietPlanService(DietPlanRepository repository, TacoApiClient tacoApiClient) {
        this.repository = repository;
        this.tacoApiClient = tacoApiClient;
    }

    public List<Plan> listPlans(UUID accountId) throws SQLException, InterruptedException {
        Map<Integer, TacoFood> foods = new HashMap<>();
        List<Plan> plans = new ArrayList<>();
        for (DietPlanRepository.PlanData plan : repository.findPlans(accountId)) {
            plans.add(toPlan(plan, foods));
        }
        return plans;
    }

    public Optional<Plan> findPlan(UUID accountId, UUID planId) throws SQLException, InterruptedException {
        Optional<DietPlanRepository.PlanData> stored = repository.findPlan(accountId, planId);
        if (stored.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(toPlan(stored.get(), new HashMap<>()));
    }

    public Plan createPlan(UUID accountId, String name) throws SQLException {
        return toPlanWithoutTaco(repository.createPlan(accountId, validateName(name, 160, "plano")));
    }

    public Optional<Plan> updatePlan(UUID accountId, UUID planId, String name)
            throws SQLException, InterruptedException {
        if (!repository.updatePlan(accountId, planId, validateName(name, 160, "plano"))) {
            return Optional.empty();
        }
        return findPlan(accountId, planId);
    }

    public boolean deletePlan(UUID accountId, UUID planId) throws SQLException {
        return repository.deletePlan(accountId, planId);
    }

    public Optional<Plan> createMeal(
            UUID accountId, UUID planId, String name, Integer displayOrder)
            throws SQLException, InterruptedException {
        validateName(name, 120, "refeição");
        validateDisplayOrder(displayOrder);
        Optional<UUID> mealId = repository.createMeal(accountId, planId, name.strip(), displayOrder);
        return mealId.isEmpty() ? Optional.empty() : findPlan(accountId, planId);
    }

    public Optional<Plan> updateMeal(
            UUID accountId, UUID planId, UUID mealId, String name, Integer displayOrder)
            throws SQLException, InterruptedException {
        validateName(name, 120, "refeição");
        validateDisplayOrder(displayOrder);
        if (!repository.updateMeal(accountId, planId, mealId, name.strip(), displayOrder)) {
            return Optional.empty();
        }
        return findPlan(accountId, planId);
    }

    public Optional<Plan> deleteMeal(UUID accountId, UUID planId, UUID mealId)
            throws SQLException, InterruptedException {
        if (!repository.deleteMeal(accountId, planId, mealId)) {
            return Optional.empty();
        }
        return findPlan(accountId, planId);
    }

    public Optional<Plan> createFood(
            UUID accountId, UUID planId, UUID mealId, Integer tacoFoodId, BigDecimal quantityG)
            throws SQLException, InterruptedException {
        int validFoodId = validateFoodId(tacoFoodId);
        BigDecimal validQuantity = validateQuantity(quantityG);
        getTacoFood(validFoodId);
        Optional<UUID> foodId = repository.createFood(
                accountId, planId, mealId, validFoodId, validQuantity);
        return foodId.isEmpty() ? Optional.empty() : findPlan(accountId, planId);
    }

    public Optional<Plan> updateFood(
            UUID accountId, UUID planId, UUID mealId, UUID foodId, BigDecimal quantityG)
            throws SQLException, InterruptedException {
        BigDecimal validQuantity = validateQuantity(quantityG);
        if (!repository.updateFood(accountId, planId, mealId, foodId, validQuantity)) {
            return Optional.empty();
        }
        return findPlan(accountId, planId);
    }

    public Optional<Plan> deleteFood(UUID accountId, UUID planId, UUID mealId, UUID foodId)
            throws SQLException, InterruptedException {
        if (!repository.deleteFood(accountId, planId, mealId, foodId)) {
            return Optional.empty();
        }
        return findPlan(accountId, planId);
    }

    private Plan toPlanWithoutTaco(DietPlanRepository.PlanData plan) {
        List<Meal> meals = plan.meals().stream()
                .map(meal -> new Meal(meal.id(), meal.name(), meal.displayOrder(), List.of(), Nutrients.empty()))
                .toList();
        return new Plan(
                plan.id(), plan.name(), plan.createdAt().toString(), plan.updatedAt().toString(), meals,
                Nutrients.empty());
    }

    private Plan toPlan(DietPlanRepository.PlanData plan, Map<Integer, TacoFood> cache)
            throws InterruptedException {
        List<Meal> meals = new ArrayList<>();
        for (DietPlanRepository.MealData meal : plan.meals()) {
            List<Food> foods = new ArrayList<>();
            for (DietPlanRepository.FoodData food : meal.foods()) {
                TacoFood tacoFood = cache.get(food.tacoFoodId());
                if (tacoFood == null) {
                    tacoFood = getTacoFood(food.tacoFoodId());
                    cache.put(food.tacoFoodId(), tacoFood);
                }
                foods.add(new Food(
                        food.id(),
                        tacoFood.id(),
                        tacoFood.description(),
                        tacoFood.category(),
                        food.quantityG(),
                        calculate(tacoFood, food.quantityG())));
            }
            meals.add(new Meal(
                    meal.id(),
                    meal.name(),
                    meal.displayOrder(),
                    foods,
                    sum(foods.stream().map(Food::nutrients).toList())));
        }
        return new Plan(
                plan.id(),
                plan.name(),
                plan.createdAt().toString(),
                plan.updatedAt().toString(),
                meals,
                sum(meals.stream().map(Meal::totals).toList()));
    }

    private TacoFood getTacoFood(int tacoFoodId) throws InterruptedException {
        try {
            return tacoApiClient.getFood(tacoFoodId);
        } catch (TacoApiClient.TacoApiException exception) {
            throw new TacoLookupException(exception, exception.getStatusCode());
        } catch (java.io.IOException exception) {
            throw new TacoLookupException(exception);
        }
    }

    public static Nutrients calculate(TacoFood food, BigDecimal quantityG) {
        return calculate(
                food.energyKcal(),
                food.proteinGrams(),
                food.carbohydrateGrams(),
                food.lipidsGrams(),
                quantityG);
    }

    public static Nutrients calculate(
            BigDecimal energyKcalPer100g,
            BigDecimal proteinGPer100g,
            BigDecimal carbohydrateGPer100g,
            BigDecimal lipidsGPer100g,
            BigDecimal quantityG) {
        return new Nutrients(
                calculate(energyKcalPer100g, quantityG),
                calculate(proteinGPer100g, quantityG),
                calculate(carbohydrateGPer100g, quantityG),
                calculate(lipidsGPer100g, quantityG));
    }

    private static BigDecimal calculate(BigDecimal per100g, BigDecimal quantityG) {
        return per100g == null ? null : per100g.multiply(quantityG).divide(HUNDRED);
    }

    public static Nutrients sum(List<Nutrients> values) {
        return new Nutrients(
                sumValue(values.stream().map(Nutrients::energyKcal).toList()),
                sumValue(values.stream().map(Nutrients::proteinG).toList()),
                sumValue(values.stream().map(Nutrients::carbohydrateG).toList()),
                sumValue(values.stream().map(Nutrients::lipidsG).toList()));
    }

    private static BigDecimal sumValue(List<BigDecimal> values) {
        if (values.stream().anyMatch(value -> value == null)) {
            return null;
        }
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String validateName(String name, int maxLength, String field) {
        if (name == null || name.isBlank() || name.strip().length() > maxLength) {
            throw new IllegalArgumentException(
                    "O nome da " + field + " deve ter entre 1 e " + maxLength + " caracteres");
        }
        return name.strip();
    }

    private static void validateDisplayOrder(Integer displayOrder) {
        if (displayOrder != null && displayOrder < 0) {
            throw new IllegalArgumentException("A ordem de exibição não pode ser negativa");
        }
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

    public record Plan(
            UUID id, String name, String createdAt, String updatedAt,
            List<Meal> meals, Nutrients totals) {
    }

    public record Meal(UUID id, String name, int displayOrder, List<Food> foods, Nutrients totals) {
    }

    public record Food(
            UUID id,
            int tacoFoodId,
            String description,
            String category,
            BigDecimal quantityG,
            Nutrients nutrients) {
    }

    public record Nutrients(
            BigDecimal energyKcal, BigDecimal proteinG, BigDecimal carbohydrateG, BigDecimal lipidsG) {
        public static Nutrients empty() {
            return new Nutrients(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
    }

    public static final class TacoLookupException extends RuntimeException {
        private final int statusCode;

        public TacoLookupException(Throwable cause) {
            this(cause, 502);
        }

        public TacoLookupException(Throwable cause, int statusCode) {
            super("Não foi possível consultar os dados nutricionais TACO", cause);
            this.statusCode = statusCode;
        }

        public int getStatusCode() {
            return statusCode;
        }
    }
}
