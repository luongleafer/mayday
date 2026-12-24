package mayday.entities.lesion;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.nguoi.TaiKhoan;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Tệp đính kèm (ảnh hoặc tài liệu) gắn với một hồ sơ bệnh án.
 */
@Entity
@Table(name = "tepdinhkem")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TepDinhKem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_tep_dinh_kem")
    private Long maTepDinhKem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ma_ho_so", nullable = false)
    @JsonIgnore
    private HoSoBenhAn hoSoBenhAn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_tai_khoan")
    @JsonIgnore
    private TaiKhoan taiKhoan;

    @Column(name = "ten_tep_goc", nullable = false, length = 255)
    private String tenTepGoc;

    @Column(name = "duong_dan_luu_tru", nullable = false, length = 500)
    private String duongDanLuuTru;

    @Column(name = "duong_dan_url", length = 500)
    private String duongDanUrl;

    @Column(name = "dinh_dang_tep", length = 50)
    private String dinhDangTep;

    @Column(name = "loai_phuong_tien", length = 50)
    private String loaiPhuongTien;

    @Column(name = "dung_luong_byte")
    private Long dungLuongByte;

    @Column(name = "phan_loai_muc_dich", length = 100)
    private String phanLoaiMucDich;

    @Column(name = "mo_ta_tep", columnDefinition = "text")
    private String moTaTep;

    @Column(name = "diem_do_mo", precision = 6, scale = 2)
    private BigDecimal diemDoMo;

    @Column(name = "thoi_diem_tao", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime thoiDiemTao;

    @Column(name = "thoi_diem_cap_nhat", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime thoiDiemCapNhat;
}
