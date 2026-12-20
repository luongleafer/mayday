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

import java.time.OffsetDateTime;

/**
 * Vị trí cơ thể bị tổn thương thuộc một đợt theo dõi.
 */
@Entity
@Table(name = "vitritonthuong")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ViTriTonThuong {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_vi_tri_ton_thuong")
    private Long maViTriTonThuong;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ma_dot_ton_thuong_da", nullable = false)
    @JsonIgnore
    private DotTonThuongDa dotTonThuongDa;

    @Column(name = "vi_tri_co_the", length = 255)
    private String viTriCoThe;

    @Column(name = "thoi_diem_xuat_hien")
    private OffsetDateTime thoiDiemXuatHien;

    @Column(name = "ten_thuoc_lien_quan", length = 255)
    private String tenThuocLienQuan;

    @Column(name = "thoi_gian_dung_thuoc_truoc_khi_xuat_hien", length = 100)
    private String thoiGianDungThuocTruocKhiXuatHien;

    @Column(name = "hoan_canh_xuat_hien", length = 255)
    private String hoanCanhXuatHien;

    @Column(name = "hoan_canh_xuat_hien_khac", columnDefinition = "text")
    private String hoanCanhXuatHienKhac;

    @Column(name = "don_vi_thoi_gian", length = 50)
    private String donViThoiGian;

    @Column(name = "thoi_diem_tao", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime thoiDiemTao;

    @Column(name = "thoi_diem_cap_nhat", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime thoiDiemCapNhat;
}
