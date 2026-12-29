package mayday.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mayday.entities.nguoi.Gender;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PatientItemDto {

    public PatientItemDto(Long userId, String fullName, String phone, Gender gender, Integer yearOfBirth) {
        this.userId = userId;
        this.fullName = fullName;
        this.phone = phone;
        this.gender = gender;
        this.yearOfBirth = yearOfBirth;
    }

    public PatientItemDto(Long userId, String fullName, String phone, Gender gender, Integer yearOfBirth,
                          String province, String ward, String addressDetail, String hisCode, String occupation,
                          String ethnic, java.time.LocalDate insuranceExpireDate, String insuranceCardNumber,
                          String guardianInfo, String guardianPhone) {
        this(userId, fullName, phone, gender, yearOfBirth);
        this.province = province;
        this.ward = ward;
        this.addressDetail = addressDetail;
        this.hisCode = hisCode;
        this.occupation = occupation;
        this.ethnic = ethnic;
        this.insuranceExpireDate = insuranceExpireDate;
        this.insuranceCardNumber = insuranceCardNumber;
        this.guardianInfo = guardianInfo;
        this.guardianPhone = guardianPhone;
    }

    @JsonProperty("user_id")
    private Long userId;

    @JsonProperty("full_name")
    private String fullName;

    @JsonProperty("phone")
    private String phone;

    @JsonProperty("gender")
    private Gender gender;

    @JsonProperty("year_of_birth")
    @Min(1900)
    private Integer yearOfBirth;

    private String province;
    private String ward;
    @JsonProperty("address_detail") private String addressDetail;
    @JsonProperty("his_code") private String hisCode;
    private String occupation;
    private String ethnic;
    @JsonProperty("insurance_card_number") private String insuranceCardNumber;
    @JsonProperty("insurance_expire_date") private java.time.LocalDate insuranceExpireDate;
    @JsonProperty("guardian_info") private String guardianInfo;
    @JsonProperty("guardian_phone") private String guardianPhone;
}
