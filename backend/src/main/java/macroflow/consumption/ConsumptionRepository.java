package macroflow.consumption;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import macroflow.config.DatabaseConfig;

final class ConsumptionRepository {
    List<RecordData> findRecords(UUID accountId, LocalDate consumedOn) throws SQLException {
        try (Connection connection = DatabaseConfig.openConnection()) {
            List<RecordData> records = new ArrayList<>();
            String sql = consumedOn == null
                    ? """
                            SELECT id, consumed_on, meal_name, created_at
                            FROM consumption_record
                            WHERE account_id = ?
                            ORDER BY consumed_on DESC, created_at ASC, id ASC
                            """
                    : """
                            SELECT id, consumed_on, meal_name, created_at
                            FROM consumption_record
                            WHERE account_id = ? AND consumed_on = ?
                            ORDER BY created_at ASC, id ASC
                            """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, accountId);
                if (consumedOn != null) {
                    statement.setDate(2, Date.valueOf(consumedOn));
                }
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        records.add(readRecord(connection, result));
                    }
                }
            }
            return records;
        }
    }

    Optional<RecordData> findRecord(UUID accountId, UUID recordId) throws SQLException {
        try (Connection connection = DatabaseConfig.openConnection()) {
            return findRecord(connection, accountId, recordId);
        }
    }

    RecordData createRecord(UUID accountId, LocalDate consumedOn, String mealName) throws SQLException {
        UUID recordId = UUID.randomUUID();
        String sql = """
                INSERT INTO consumption_record (id, account_id, consumed_on, meal_name)
                VALUES (?, ?, ?, ?)
                """;
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, recordId);
            statement.setObject(2, accountId);
            statement.setDate(3, Date.valueOf(consumedOn));
            statement.setString(4, mealName);
            statement.executeUpdate();
            return findRecord(connection, accountId, recordId).orElseThrow();
        }
    }

    boolean updateRecord(UUID accountId, UUID recordId, LocalDate consumedOn, String mealName)
            throws SQLException {
        String sql = """
                UPDATE consumption_record
                SET consumed_on = ?, meal_name = ?
                WHERE id = ? AND account_id = ?
                """;
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setDate(1, Date.valueOf(consumedOn));
            statement.setString(2, mealName);
            statement.setObject(3, recordId);
            statement.setObject(4, accountId);
            return statement.executeUpdate() == 1;
        }
    }

    boolean deleteRecord(UUID accountId, UUID recordId) throws SQLException {
        String sql = "DELETE FROM consumption_record WHERE id = ? AND account_id = ?";
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, recordId);
            statement.setObject(2, accountId);
            return statement.executeUpdate() == 1;
        }
    }

    Optional<UUID> createFood(
            UUID accountId,
            UUID recordId,
            int tacoFoodId,
            String foodDescription,
            String sourceVersion,
            BigDecimal quantityG,
            BigDecimal energyKcalPer100g,
            BigDecimal proteinGPer100g,
            BigDecimal carbohydrateGPer100g,
            BigDecimal lipidsGPer100g) throws SQLException {
        UUID foodId = UUID.randomUUID();
        String sql = """
                INSERT INTO consumed_food (
                    id, consumption_record_id, taco_food_id, food_description, source_version,
                    quantity_g, energy_kcal_per_100g, protein_g_per_100g,
                    carbohydrate_g_per_100g, lipids_g_per_100g
                )
                SELECT ?, consumption_record.id, ?, ?, ?, ?, ?, ?, ?, ?
                FROM consumption_record
                WHERE consumption_record.id = ? AND consumption_record.account_id = ?
                """;
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, foodId);
            statement.setInt(2, tacoFoodId);
            statement.setString(3, foodDescription);
            statement.setString(4, sourceVersion);
            statement.setBigDecimal(5, quantityG);
            statement.setBigDecimal(6, energyKcalPer100g);
            statement.setBigDecimal(7, proteinGPer100g);
            statement.setBigDecimal(8, carbohydrateGPer100g);
            statement.setBigDecimal(9, lipidsGPer100g);
            statement.setObject(10, recordId);
            statement.setObject(11, accountId);
            return statement.executeUpdate() == 1 ? Optional.of(foodId) : Optional.empty();
        }
    }

    boolean updateFood(UUID accountId, UUID recordId, UUID foodId, BigDecimal quantityG)
            throws SQLException {
        String sql = """
                UPDATE consumed_food
                SET quantity_g = ?
                WHERE id = ? AND consumption_record_id = ?
                    AND EXISTS (
                        SELECT 1 FROM consumption_record
                        WHERE consumption_record.id = consumed_food.consumption_record_id
                          AND consumption_record.account_id = ?
                    )
                """;
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, quantityG);
            statement.setObject(2, foodId);
            statement.setObject(3, recordId);
            statement.setObject(4, accountId);
            return statement.executeUpdate() == 1;
        }
    }

    boolean deleteFood(UUID accountId, UUID recordId, UUID foodId) throws SQLException {
        String sql = """
                DELETE FROM consumed_food
                WHERE id = ? AND consumption_record_id = ?
                    AND EXISTS (
                        SELECT 1 FROM consumption_record
                        WHERE consumption_record.id = consumed_food.consumption_record_id
                          AND consumption_record.account_id = ?
                    )
                """;
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, foodId);
            statement.setObject(2, recordId);
            statement.setObject(3, accountId);
            return statement.executeUpdate() == 1;
        }
    }

    private Optional<RecordData> findRecord(Connection connection, UUID accountId, UUID recordId)
            throws SQLException {
        String sql = """
                SELECT id, consumed_on, meal_name, created_at
                FROM consumption_record
                WHERE id = ? AND account_id = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, recordId);
            statement.setObject(2, accountId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(readRecord(connection, result));
            }
        }
    }

    private RecordData readRecord(Connection connection, ResultSet result) throws SQLException {
        UUID recordId = result.getObject("id", UUID.class);
        LocalDate consumedOn = result.getDate("consumed_on").toLocalDate();
        String mealName = result.getString("meal_name");
        Instant createdAt = result.getTimestamp("created_at").toInstant();
        return new RecordData(recordId, consumedOn, mealName, createdAt, findFoods(connection, recordId));
    }

    private List<ConsumedFoodData> findFoods(Connection connection, UUID recordId) throws SQLException {
        String sql = """
                SELECT id, taco_food_id, food_description, source_version, quantity_g,
                       energy_kcal_per_100g, protein_g_per_100g,
                       carbohydrate_g_per_100g, lipids_g_per_100g
                FROM consumed_food
                WHERE consumption_record_id = ?
                ORDER BY id
                """;
        List<ConsumedFoodData> foods = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, recordId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    foods.add(new ConsumedFoodData(
                            result.getObject("id", UUID.class),
                            result.getInt("taco_food_id"),
                            result.getString("food_description"),
                            result.getString("source_version"),
                            result.getBigDecimal("quantity_g"),
                            result.getBigDecimal("energy_kcal_per_100g"),
                            result.getBigDecimal("protein_g_per_100g"),
                            result.getBigDecimal("carbohydrate_g_per_100g"),
                            result.getBigDecimal("lipids_g_per_100g")));
                }
            }
        }
        return foods;
    }

    record RecordData(
            UUID id, LocalDate consumedOn, String mealName, Instant createdAt,
            List<ConsumedFoodData> foods) {
    }

    record ConsumedFoodData(
            UUID id,
            int tacoFoodId,
            String foodDescription,
            String sourceVersion,
            BigDecimal quantityG,
            BigDecimal energyKcalPer100g,
            BigDecimal proteinGPer100g,
            BigDecimal carbohydrateGPer100g,
            BigDecimal lipidsGPer100g) {
    }
}
