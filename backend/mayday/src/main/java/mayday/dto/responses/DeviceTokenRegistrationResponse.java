package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;

public record DeviceTokenRegistrationResponse(
        @JsonProperty("ma_thiet_bi") Long maThietBi,
        @JsonProperty("ma_tai_khoan") Long maTaiKhoan,
        @JsonProperty("ma_ung_dung") String maUngDung,
        @JsonProperty("nha_cung_cap") String nhaCungCap,
        @JsonProperty("nen_tang") String nenTang,
        @JsonProperty("token") String token,
        @JsonProperty("thoi_diem_tao") OffsetDateTime thoiDiemTao,
        @JsonProperty("thoi_diem_cap_nhat") OffsetDateTime thoiDiemCapNhat
) {
}
