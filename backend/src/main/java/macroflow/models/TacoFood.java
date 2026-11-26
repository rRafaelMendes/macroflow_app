package macroflow.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TacoFood(
        int id,
        String description,
        String category,
        @JsonProperty("energy_kcal") BigDecimal energyKcal,
        @JsonProperty("protein_g") BigDecimal proteinGrams,
        @JsonProperty("carbohydrate_g") BigDecimal carbohydrateGrams,
        @JsonProperty("lipids_g") BigDecimal lipidsGrams) {
}