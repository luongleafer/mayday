package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mayday.entities.nguoi.Gender;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CreatePatientRequestDto {

    // Ánh xạ bảng 'nguoi'
    @JsonProperty("full_name")
    @NotBlank
    @Size(max = 150)
    private String fullName;

    @JsonProperty("date_of_birth")
    @PastOrPresent
    private LocalDate dateOfBirth;

    @JsonProperty("gender")
    private Gender gender;

    @JsonProperty("phone")
    @NotBlank
    @Pattern(regexp = "\\d{10}")
    private String phone;

    @JsonProperty("province")
    @Size(max = 100)
    private String province;

    @JsonProperty("ward")
    @Size(max = 100)
    private String ward;

    @JsonProperty("address_detail")
    @Size(max = 255)
    private String addressDetail;

    // Ánh xạ bảng 'benhnhan'
    @JsonProperty("his_code")
    @Size(max = 50)
    private String hisCode;

    @JsonProperty("occupation")
    @Pattern(regexp = "Cong nhan|Nong dan|Hoc sinh - Sinh vien|Can bo cong chuc|Khac")
    private String occupation;

    @JsonProperty("ethnic")
    @Size(max = 50)
    private String ethnic;

    @JsonProperty("insurance_card_number")
    @Size(max = 30)
    private String insuranceCardNumber;

    @JsonProperty("insurance_expire_date")
    private LocalDate insuranceExpireDate;

    @JsonProperty("guardian_info")
    private String guardianInfo;

    @JsonProperty("guardian_phone")
    private String guardianPhone;

    // Ánh xạ bảng 'taikhoan'
    @JsonProperty("password")
    @NotBlank
    @Size(min = 6)
    private String password;
}
