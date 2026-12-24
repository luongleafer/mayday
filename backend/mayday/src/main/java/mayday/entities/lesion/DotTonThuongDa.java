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
import mayday.entities.hosobenhan.BenhAnMayDayMan;
import mayday.entities.nguoi.BenhNhan;

import java.time.OffsetDateTime;

/**
 * Đợt tổn thương da của bệnh nhân, gắn với bệnh án mề đay mạn.
 */
@Entity
@Table(name = "dottonthuongda")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DotTonThuongDa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_dot_ton_thuong_da")
    private Long maDotTonThuongDa;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ma_benh_nhan", nullable = false)
    @JsonIgnore
    private BenhNhan benhNhan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_ho_so_man")
    @JsonIgnore
    private BenhAnMayDayMan benhAnMayDayMan;

    @Column(name = "ten_dot_ton_thuong_da", length = 255)
    private String tenDotTonThuongDa;

    @Column(name = "thoi_diem_xuat_hien")
    private OffsetDateTime thoiDiemXuatHien;

    @Column(name = "hoan_canh_xuat_hien", length = 255)
    private String hoanCanhXuatHien;

    @Column(name = "hoan_canh_xuat_hien_khac", columnDefinition = "text")
    private String hoanCanhXuatHienKhac;

    @Column(name = "ten_thuoc_dung_gan_thoi_diem_xuat_hien", length = 255)
    private String tenThuocDungGanThoiDiemXuatHien;

    @Column(name = "thoi_gian_dung_thuoc_truoc_khi_xuat_hien", length = 100)
    private String thoiGianDungThuocTruocKhiXuatHien;

    @Column(name = "don_vi_thoi_gian", length = 50)
    private String donViThoiGian;

    @Column(name = "chi_tiet_dot_ton_thuong", columnDefinition = "text")
    private String chiTietDotTonThuong;

    @Column(name = "thoi_diem_tao", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime thoiDiemTao;

    @Column(name = "thoi_diem_cap_nhat", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime thoiDiemCapNhat;
}
