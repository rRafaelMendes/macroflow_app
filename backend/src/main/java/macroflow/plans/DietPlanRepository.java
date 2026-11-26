package macroflow.plans;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import macroflow.config.DatabaseConfig;

final class DietPlanRepository {
    List<PlanData> findPlans(UUID accountId) throws SQLException {
        try (Connection connection = DatabaseConfig.openConnection()) {
            List<PlanData> plans = new ArrayList<>();
            String sql = """
                    SELECT id, name, created_at, updated_at
                    FROM diet_plan
                    WHERE account_id = ?
                    ORDER BY created_at, id
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, accountId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        plans.add(readPlan(connection, result));
                    }
                }
            }
            return plans;
        }
    }

    Optional<PlanData> findPlan(UUID accountId, UUID planId) throws SQLException {
        try (Connection connection = DatabaseConfig.openConnection()) {
            return findPlan(connection, accountId, planId);
        }
    }

    PlanData createPlan(UUID accountId, String name) throws SQLException {
        UUID planId = UUID.randomUUID();
        String sql = """
                INSERT INTO diet_plan (id, account_id, name)
                VALUES (?, ?, ?)
                """;
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, planId);
            statement.setObject(2, accountId);
            statement.setString(3, name);
            statement.executeUpdate();
            return findPlan(connection, accountId, planId).orElseThrow();
        }
    }

    boolean updatePlan(UUID accountId, UUID planId, String name) throws SQLException {
        String sql = """
                UPDATE diet_plan
                SET name = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND account_id = ?
                """;
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setObject(2, planId);
            statement.setObject(3, accountId);
            return statement.executeUpdate() == 1;
        }
    }

    boolean deletePlan(UUID accountId, UUID planId) throws SQLException {
        String sql = "DELETE FROM diet_plan WHERE id = ? AND account_id = ?";
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, planId);
            statement.setObject(2, accountId);
            return statement.executeUpdate() == 1;
        }
    }

    Optional<UUID> createMeal(UUID accountId, UUID planId, String name, Integer displayOrder)
            throws SQLException {
        UUID mealId = UUID.randomUUID();
        String sql = """
                INSERT INTO planned_meal (id, diet_plan_id, name, display_order)
                SELECT ?, diet_plan.id, ?, COALESCE(?, (
                    SELECT COALESCE(MAX(display_order) + 1, 0)
                    FROM planned_meal
                    WHERE diet_plan_id = diet_plan.id
                ))
                FROM diet_plan
                WHERE diet_plan.id = ? AND diet_plan.account_id = ?
                """;
        try (Connection connection = DatabaseConfig.openConnection()) {
            connection.setAutoCommit(false);
            try {
                if (!lockPlan(connection, accountId, planId)) {
                    connection.rollback();
                    return Optional.empty();
                }
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setObject(1, mealId);
                    statement.setString(2, name);
                    if (displayOrder == null) {
                        statement.setNull(3, java.sql.Types.INTEGER);
                    } else {
                        statement.setInt(3, displayOrder);
                    }
                    statement.setObject(4, planId);
                    statement.setObject(5, accountId);
                    if (statement.executeUpdate() != 1) {
                        connection.rollback();
                        return Optional.empty();
                    }
                }
                touchPlan(connection, planId);
                connection.commit();
                return Optional.of(mealId);
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    boolean updateMeal(UUID accountId, UUID planId, UUID mealId, String name, Integer displayOrder)
            throws SQLException {
        String sql = """
                UPDATE planned_meal
                SET name = ?, display_order = COALESCE(?, display_order)
                WHERE id = ? AND diet_plan_id = ?
                    AND EXISTS (
                        SELECT 1 FROM diet_plan
                        WHERE diet_plan.id = planned_meal.diet_plan_id AND diet_plan.account_id = ?
                    )
                """;
        try (Connection connection = DatabaseConfig.openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, name);
                if (displayOrder == null) {
                    statement.setNull(2, java.sql.Types.INTEGER);
                } else {
                    statement.setInt(2, displayOrder);
                }
                statement.setObject(3, mealId);
                statement.setObject(4, planId);
                statement.setObject(5, accountId);
                boolean updated = statement.executeUpdate() == 1;
                if (updated) {
                    touchPlan(connection, planId);
                }
                connection.commit();
                return updated;
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    boolean deleteMeal(UUID accountId, UUID planId, UUID mealId) throws SQLException {
        String sql = """
                DELETE FROM planned_meal
                WHERE id = ? AND diet_plan_id = ?
                    AND EXISTS (
                        SELECT 1 FROM diet_plan
                        WHERE diet_plan.id = planned_meal.diet_plan_id AND diet_plan.account_id = ?
                    )
                """;
        try (Connection connection = DatabaseConfig.openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, mealId);
                statement.setObject(2, planId);
                statement.setObject(3, accountId);
                boolean deleted = statement.executeUpdate() == 1;
                if (deleted) {
                    touchPlan(connection, planId);
                }
                connection.commit();
                return deleted;
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    Optional<UUID> createFood(UUID accountId, UUID planId, UUID mealId, int tacoFoodId, BigDecimal quantityG)
            throws SQLException {
        UUID foodId = UUID.randomUUID();
        String sql = """
                INSERT INTO planned_food (id, planned_meal_id, taco_food_id, quantity_g)
                SELECT ?, planned_meal.id, ?, ?
                FROM planned_meal
                JOIN diet_plan ON diet_plan.id = planned_meal.diet_plan_id
                WHERE planned_meal.id = ? AND planned_meal.diet_plan_id = ?
                    AND diet_plan.account_id = ?
                """;
        try (Connection connection = DatabaseConfig.openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, foodId);
                statement.setInt(2, tacoFoodId);
                statement.setBigDecimal(3, quantityG);
                statement.setObject(4, mealId);
                statement.setObject(5, planId);
                statement.setObject(6, accountId);
                if (statement.executeUpdate() != 1) {
                    connection.rollback();
                    return Optional.empty();
                }
                touchPlan(connection, planId);
                connection.commit();
                return Optional.of(foodId);
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    boolean updateFood(
            UUID accountId, UUID planId, UUID mealId, UUID foodId, BigDecimal quantityG) throws SQLException {
        String sql = """
                UPDATE planned_food
                SET quantity_g = ?
                WHERE id = ? AND planned_meal_id = ?
                    AND EXISTS (
                        SELECT 1 FROM planned_meal
                        JOIN diet_plan ON diet_plan.id = planned_meal.diet_plan_id
                        WHERE planned_meal.id = planned_food.planned_meal_id
                            AND planned_meal.diet_plan_id = ?
                            AND diet_plan.account_id = ?
                    )
                """;
        try (Connection connection = DatabaseConfig.openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setBigDecimal(1, quantityG);
                statement.setObject(2, foodId);
                statement.setObject(3, mealId);
                statement.setObject(4, planId);
                statement.setObject(5, accountId);
                boolean updated = statement.executeUpdate() == 1;
                if (updated) {
                    touchPlan(connection, planId);
                }
                connection.commit();
                return updated;
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    boolean deleteFood(UUID accountId, UUID planId, UUID mealId, UUID foodId) throws SQLException {
        String sql = """
                DELETE FROM planned_food
                WHERE id = ? AND planned_meal_id = ?
                    AND EXISTS (
                        SELECT 1 FROM planned_meal
                        JOIN diet_plan ON diet_plan.id = planned_meal.diet_plan_id
                        WHERE planned_meal.id = planned_food.planned_meal_id
                            AND planned_meal.diet_plan_id = ?
                            AND diet_plan.account_id = ?
                    )
                """;
        try (Connection connection = DatabaseConfig.openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, foodId);
                statement.setObject(2, mealId);
                statement.setObject(3, planId);
                statement.setObject(4, accountId);
                boolean deleted = statement.executeUpdate() == 1;
                if (deleted) {
                    touchPlan(connection, planId);
                }
                connection.commit();
                return deleted;
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    private static boolean lockPlan(Connection connection, UUID accountId, UUID planId) throws SQLException {
        String sql = "SELECT id FROM diet_plan WHERE id = ? AND account_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, planId);
            statement.setObject(2, accountId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private static void touchPlan(Connection connection, UUID planId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE diet_plan SET updated_at = CURRENT_TIMESTAMP WHERE id = ?")) {
            statement.setObject(1, planId);
            statement.executeUpdate();
        }
    }

    private static Optional<PlanData> findPlan(Connection connection, UUID accountId, UUID planId)
            throws SQLException {
        String sql = """
                SELECT id, name, created_at, updated_at
                FROM diet_plan
                WHERE id = ? AND account_id = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, planId);
            statement.setObject(2, accountId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(readPlan(connection, result));
            }
        }
    }

    private static PlanData readPlan(Connection connection, ResultSet result) throws SQLException {
        UUID planId = result.getObject("id", UUID.class);
        List<MealData> meals = new ArrayList<>();
        String mealSql = """
                SELECT id, name, display_order
                FROM planned_meal
                WHERE diet_plan_id = ?
                ORDER BY display_order, id
                """;
        try (PreparedStatement mealStatement = connection.prepareStatement(mealSql)) {
            mealStatement.setObject(1, planId);
            try (ResultSet mealResult = mealStatement.executeQuery()) {
                while (mealResult.next()) {
                    UUID mealId = mealResult.getObject("id", UUID.class);
                    List<FoodData> foods = new ArrayList<>();
                    String foodSql = """
                            SELECT id, taco_food_id, quantity_g
                            FROM planned_food
                            WHERE planned_meal_id = ?
                            ORDER BY id
                            """;
                    try (PreparedStatement foodStatement = connection.prepareStatement(foodSql)) {
                        foodStatement.setObject(1, mealId);
                        try (ResultSet foodResult = foodStatement.executeQuery()) {
                            while (foodResult.next()) {
                                foods.add(new FoodData(
                                        foodResult.getObject("id", UUID.class),
                                        foodResult.getInt("taco_food_id"),
                                        foodResult.getBigDecimal("quantity_g")));
                            }
                        }
                    }
                    meals.add(new MealData(
                            mealId, mealResult.getString("name"), mealResult.getInt("display_order"), foods));
                }
            }
        }
        return new PlanData(
                planId,
                result.getString("name"),
                result.getTimestamp("created_at").toInstant(),
                result.getTimestamp("updated_at").toInstant(),
                meals);
    }

    record PlanData(UUID id, String name, Instant createdAt, Instant updatedAt, List<MealData> meals) {
    }

    record MealData(UUID id, String name, int displayOrder, List<FoodData> foods) {
    }

    record FoodData(UUID id, int tacoFoodId, BigDecimal quantityG) {
    }
}
