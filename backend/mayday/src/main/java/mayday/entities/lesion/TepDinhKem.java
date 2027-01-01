package mayday.entities.lesion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.nguoi.TaiKhoan;
import org.hibernate.annotations.CurrentTimestamp;
import org.hibernate.annotations.SourceType;

import java.time.OffsetDateTime;

@Entity
@Table(name = "tepdinhkem")
@Getter
@Setter
@NoArgsConstructor
public class TepDinhKem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_tep_dinh_kem")
    private Long maTepDinhKem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_ho_so")
    private HoSoBenhAn hoSoBenhAn;

    @Column(name = "ma_ho_so", insertable = false, updatable = false)
    private Long maHoSo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ma_tai_khoan", nullable = false)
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

    @Column(name = "ma_cau_hoi")
    private Long maCauHoi;

    @Column(name = "trang_thai_anh", nullable = false, length = 20)
    private String trangThaiAnh = "ACTIVE";

    @Column(name = "ly_do_huy_anh", columnDefinition = "text")
    private String lyDoHuyAnh;

    @Column(name = "ma_nguoi_huy_anh")
    private Long maNguoiHuyAnh;

    @Column(name = "thoi_diem_huy_anh")
    private OffsetDateTime thoiDiemHuyAnh;

    @CurrentTimestamp(source = SourceType.DB)
    @Column(name = "thoi_diem_tao", nullable = false, updatable = false)
    private OffsetDateTime thoiDiemTao;

    @CurrentTimestamp(source = SourceType.DB)
    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime thoiDiemCapNhat;
}
