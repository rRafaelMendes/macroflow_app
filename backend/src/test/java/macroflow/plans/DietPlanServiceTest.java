package macroflow.plans;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;
import java.util.List;
import macroflow.models.TacoFood;
import org.junit.jupiter.api.Test;

class DietPlanServiceTest {
    @Test
    void calculatesFoodValuesForTheRequestedQuantityWithoutRounding() {
        TacoFood food = new TacoFood(
                1,
                "Alimento",
                "Categoria",
                new BigDecimal("123.456"),
                new BigDecimal("8.2"),
                new BigDecimal("15.75"),
                new BigDecimal("1.11"));

        DietPlanService.Nutrients result =
                DietPlanService.calculate(food, new BigDecimal("37.5"));

        assertEquals(new BigDecimal("46.2960"), result.energyKcal());
        assertEquals(new BigDecimal("3.075"), result.proteinG());
        assertEquals(new BigDecimal("5.90625"), result.carbohydrateG());
        assertEquals(new BigDecimal("0.41625"), result.lipidsG());
    }

    @Test
    void missingNutrientsRemainNullInItemAndAggregateTotals() {
        TacoFood food = new TacoFood(2, "Alimento", "Categoria", new BigDecimal("10"), null, null, null);
        DietPlanService.Nutrients item =
                DietPlanService.calculate(food, new BigDecimal("100"));
        DietPlanService.Nutrients total = DietPlanService.sum(List.of(item));

        assertEquals(new BigDecimal("10"), total.energyKcal());
        assertNull(total.proteinG());
        assertNull(total.carbohydrateG());
        assertNull(total.lipidsG());
    }

    @Test
    void sumsUnroundedNutrientsAcrossItems() {
        DietPlanService.Nutrients total = DietPlanService.sum(List.of(
                new DietPlanService.Nutrients(
                        new BigDecimal("10.125"), new BigDecimal("1.2"),
                        new BigDecimal("2.34"), new BigDecimal("0.5")),
                new DietPlanService.Nutrients(
                        new BigDecimal("20.375"), new BigDecimal("2.3"),
                        new BigDecimal("3.66"), new BigDecimal("0.75"))));

        assertEquals(new BigDecimal("30.500"), total.energyKcal());
        assertEquals(new BigDecimal("3.5"), total.proteinG());
        assertEquals(new BigDecimal("6.00"), total.carbohydrateG());
        assertEquals(new BigDecimal("1.25"), total.lipidsG());
    }
}
