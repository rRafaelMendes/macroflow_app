package macroflow.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TacoFoodCatalog(int total, List<TacoFoodSummary> foods) {
}