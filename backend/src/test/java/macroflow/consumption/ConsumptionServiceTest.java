package macroflow.consumption;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import macroflow.plans.DietPlanService;
import org.junit.jupiter.api.Test;

class ConsumptionServiceTest {
    @Test
    void calculatesRecordTotalsFromStoredSnapshotWithoutRounding() {
        ConsumptionRepository.ConsumedFoodData food1 = new ConsumptionRepository.ConsumedFoodData(
                UUID.randomUUID(),
                1,
                "Arroz, integral, cozido",
                ConsumptionService.SOURCE_VERSION,
                new BigDecimal("150"),
                new BigDecimal("124"),
                new BigDecimal("2.6"),
                new BigDecimal("25.8"),
                new BigDecimal("1.0"));
        ConsumptionRepository.ConsumedFoodData food2 = new ConsumptionRepository.ConsumedFoodData(
                UUID.randomUUID(),
                2,
                "Feijão, carioca, cozido",
                ConsumptionService.SOURCE_VERSION,
                new BigDecimal("50"),
                new BigDecimal("76.4"),
                new BigDecimal("4.8"),
                new BigDecimal("13.6"),
                new BigDecimal("0.5"));

        ConsumptionRepository.RecordData recordData = new ConsumptionRepository.RecordData(
                UUID.randomUUID(),
                LocalDate.of(2026, 11, 25),
                "Almoço",
                Instant.parse("2026-11-25T12:00:00Z"),
                List.of(food1, food2));

        ConsumptionService.Record record = ConsumptionService.toRecord(recordData);

        assertEquals(0, new BigDecimal("224.2").compareTo(record.totals().energyKcal()));
        assertEquals(0, new BigDecimal("6.3").compareTo(record.totals().proteinG()));
        assertEquals(0, new BigDecimal("45.5").compareTo(record.totals().carbohydrateG()));
        assertEquals(0, new BigDecimal("1.75").compareTo(record.totals().lipidsG()));
    }

    @Test
    void preservesNullForMissingNutrientsInSnapshotTotals() {
        ConsumptionRepository.ConsumedFoodData food = new ConsumptionRepository.ConsumedFoodData(
                UUID.randomUUID(),
                10,
                "Alimento sem lipídios",
                ConsumptionService.SOURCE_VERSION,
                new BigDecimal("100"),
                new BigDecimal("80"),
                new BigDecimal("2.0"),
                new BigDecimal("18.0"),
                null);

        ConsumptionRepository.RecordData recordData = new ConsumptionRepository.RecordData(
                UUID.randomUUID(),
                LocalDate.of(2026, 11, 25),
                "Café da manhã",
                Instant.parse("2026-11-25T08:00:00Z"),
                List.of(food));

        ConsumptionService.Record record = ConsumptionService.toRecord(recordData);

        assertEquals(new BigDecimal("80"), record.totals().energyKcal());
        assertNull(record.totals().lipidsG());
    }

    @Test
    void returnsZeroTotalsWhenRecordHasNoFoods() {
        ConsumptionRepository.RecordData emptyRecord = new ConsumptionRepository.RecordData(
                UUID.randomUUID(),
                LocalDate.of(2026, 11, 25),
                "Lanche",
                Instant.parse("2026-11-25T16:00:00Z"),
                List.of());

        ConsumptionService.Record record = ConsumptionService.toRecord(emptyRecord);

        assertEquals(DietPlanService.Nutrients.empty(), record.totals());
    }

    @Test
    void rejectsInvalidRecordInputs() {
        ConsumptionService service = new ConsumptionService(null, null);
        UUID accountId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class,
                () -> service.createRecord(accountId, null, "Almoço"));
        assertThrows(IllegalArgumentException.class,
                () -> service.createRecord(accountId, LocalDate.of(2026, 11, 25), "   "));
    }
}
