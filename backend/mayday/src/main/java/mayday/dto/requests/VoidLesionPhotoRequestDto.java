package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class VoidLesionPhotoRequestDto {
    @JsonProperty("reason")
    private String reason;
}
