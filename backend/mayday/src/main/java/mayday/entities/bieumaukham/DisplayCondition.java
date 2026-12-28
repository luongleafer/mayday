package mayday.entities.bieumaukham;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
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
}
