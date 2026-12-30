package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class RegisterDeviceTokenRequest {

    @JsonProperty("fcm_token")
    @NotBlank
    @Size(max = 1024)
    private String fcmToken;

    @JsonProperty("device_type")
    @Pattern(regexp = "(?i)^\\s*(ANDROID|IOS|WEB)?\\s*$")
    private String deviceType;
}
