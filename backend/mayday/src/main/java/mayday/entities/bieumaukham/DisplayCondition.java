package mayday.entities.bieumaukham;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
public class DisplayCondition {

    @JsonProperty("gia_tri")
    private String answerMatch;

    @JsonProperty("thuoc_tap_gia_tri")
    private List<String> anyAnswersMatch;

    @JsonProperty("gia_tri_nho_nhat")
    private BigDecimal minimumValue;

    @JsonProperty("gia_tri_lon_nhat")
    private BigDecimal maximumValue;

    // Schema conditions evolve independently from this DTO. Keep keys such as
    // "conditions", "equals", and "option_codes" when reading and returning JSONB.
    private final Map<String, Object> additionalProperties = new LinkedHashMap<>();

    @JsonAnySetter
    public void putAdditionalProperty(String name, Object value) {
        additionalProperties.put(name, value);
    }

    @JsonAnyGetter
    public Map<String, Object> getAdditionalProperties() {
        return additionalProperties;
    }
}
