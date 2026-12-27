package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;
import java.util.Map;

public record NotificationItemResponse(
        @JsonProperty("ma_thong_bao") Long maThongBao,
        @JsonProperty("ma_tai_khoan") Long maTaiKhoan,
        @JsonProperty("ma_loai_thong_bao") String maLoaiThongBao,
        @JsonProperty("ma_ung_dung") String maUngDung,
        @JsonProperty("tieu_de") String tieuDe,
        @JsonProperty("noi_dung") String noiDung,
        @JsonProperty("du_lieu") Map<String, Object> duLieu,
        @JsonProperty("thoi_diem_tao") OffsetDateTime thoiDiemTao,
        @JsonProperty("thoi_diem_doc") OffsetDateTime thoiDiemDoc
) {
}
