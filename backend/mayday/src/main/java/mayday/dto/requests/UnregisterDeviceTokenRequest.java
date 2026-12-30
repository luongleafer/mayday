package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UnregisterDeviceTokenRequest {

    @JsonProperty("fcm_token")
    @NotBlank
    @Size(max = 1024)
    private String fcmToken;
}
