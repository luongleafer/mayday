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

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Ảnh chụp và chỉ số theo dõi tiến triển của tổn thương.
 */
@Entity
@Table(name = "anhchuptonthuong")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnhChupTonThuong {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_anh")
    private Long maAnh;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ma_tep_dinh_kem", nullable = false)
    @JsonIgnore
    private TepDinhKem tepDinhKem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_dot_ton_thuong_da")
    @JsonIgnore
    private DotTonThuongDa dotTonThuongDa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_vi_tri_ton_thuong")
    @JsonIgnore
    private ViTriTonThuong viTriTonThuong;

    @Column(name = "thoi_diem_chup", nullable = false)
    private OffsetDateTime thoiDiemChup;

    @Column(name = "moc_tien_trien", length = 50)
    private String mocTienTrien;

    @Column(name = "diem_ngua_nrs")
    private Short diemNguaNrs;

    @Column(name = "diem_dau_nrs")
    private Short diemDauNrs;

    @Column(name = "diem_bong_rat_nrs")
    private Short diemBongRatNrs;

    @Column(name = "so_luong_not_san")
    private Integer soLuongNotSan;

    @Column(name = "chi_so_auas_cuc_bo", precision = 5, scale = 2)
    private BigDecimal chiSoAuasCucBo;

    @Column(name = "url_anh", length = 500)
    private String urlAnh;

    @Column(name = "thoi_diem_tao", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime thoiDiemTao;

    @Column(name = "thoi_diem_cap_nhat", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime thoiDiemCapNhat;
}
