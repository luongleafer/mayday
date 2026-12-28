package mayday.entities.hosobenhan;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import jakarta.persistence.*;
import lombok.*;
import mayday.entities.bieumaukham.MauBieu;
import mayday.entities.nguoi.BenhNhan;
import mayday.entities.nguoi.Nguoi;
import mayday.entities.nguoi.NhanVien;
import mayday.entities.phienkham.PhienKham;
import org.hibernate.annotations.EmbeddedColumnNaming;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@Entity
@Table(name = "hosobenhan")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HoSoBenhAn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long maHoSo;

    @Column(name = "maBenhNhan", insertable = false, updatable = false)
    private Long maBenhNhan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maBenhNhan", referencedColumnName = "maBenhNhan")
    @JsonIgnore
    private BenhNhan benhNhan;

    @JsonIgnore
    public List<PhienKham> getDanhSachPhienKham() {
        return danhSachPhienKham;
    }

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL, mappedBy = "hoSoBenhAn")
    private List<PhienKham> danhSachPhienKham;

    @OneToOne(fetch = FetchType.EAGER, mappedBy = "hoSoBenhAn")
    private HoanCanhKhoiphatDiUng hoanCanhKhoiphatDiUng;

    private String loaiBenhAn;


    @Column(insertable = false, updatable = false)
    private Long maSubtypeCap;

    @OneToOne(mappedBy = "hoSoBenhAn", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @JsonIgnore
    private BenhAnMayDayCap benhAnMayDayCap;

    @OneToOne(mappedBy = "hoSoBenhAn", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @JsonIgnore
    private BenhAnMayDayMan benhAnMayDayMan;

    @Column(insertable = false, updatable = false)
    private Long maSubtypeMan;

    private String trangThai;

    @Embedded
    @EmbeddedColumnNaming("%s")
    @JsonUnwrapped
    @Fetch(FetchMode.JOIN)
    private GenericRecordInformation genericRecordInformation;

    @Column(insertable = false, updatable = false)
    private Long maMauBanDau;

    @ManyToOne
    @JoinColumn(name = "maMauBanDau", referencedColumnName = "maMau")
    private MauBieu mauBanDau;

    @Column(insertable = false, updatable = false)
    private Long maNguoiTao;

    @ManyToOne
    @JoinColumn(name = "maNguoiTao", referencedColumnName = "maNguoi")
    @Setter
    private Nguoi nguoiTao;

}
