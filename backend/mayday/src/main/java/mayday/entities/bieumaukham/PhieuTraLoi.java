package mayday.entities.bieumaukham;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.nguoi.BenhNhan;
import mayday.entities.nguoi.Nguoi;
import mayday.entities.phienkham.PhienKham;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.CurrentTimestamp;
import org.hibernate.annotations.SourceType;
import org.hibernate.generator.EventType;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Biểu diễn một lần trả lời một biểu mẫu trong hệ thống.
 * Ứng với bảng {@code phieutraloi}.
 */
@Entity
@Table(name = "phieutraloi",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"maPhieu", "maMau"}),
                @UniqueConstraint(columnNames = {"maPhieu", "loaiMau"})
        }
)
@Getter
@NoArgsConstructor
public class PhieuTraLoi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long maPhieu;

    @Column(insertable = false, updatable = false, nullable = false)
    private Long maMau;

    @Column(length = 30, insertable = false, updatable = false, nullable = false)
    private String loaiMau;

    @Setter
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "maMau", referencedColumnName = "maMau", nullable = false, updatable = false),
            @JoinColumn(name = "loaiMau", referencedColumnName = "loaiMau", nullable = false, updatable = false)
    })
    private MauBieu mauBieu;

    @Column(insertable = false, updatable = false)
    private Long maBenhNhan;

    @Setter
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maBenhNhan", referencedColumnName = "maBenhNhan")
    private BenhNhan benhNhan;

    @Column(insertable = false, updatable = false)
    private Long maHoSo;

    @Setter
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maHoSo", referencedColumnName = "maHoSo")
    private HoSoBenhAn hoSoBenhAn;

    @Column(insertable = false, updatable = false)
    private Long maPhienKham;

    @Setter
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maPhienKham", referencedColumnName = "maPhienKham")
    private PhienKham phienKham;

    @Column(insertable = false, updatable = false)
    private Long maNguoiTraLoi;

    @Setter
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maNguoiTraLoi", referencedColumnName = "maNguoi")
    private Nguoi nguoiTraLoi;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    @ColumnDefault("'DANG_TRA_LOI'")
    private TrangThaiPhieuType trangThai = TrangThaiPhieuType.DANG_TRA_LOI;

    @CurrentTimestamp(event = EventType.INSERT, source = SourceType.DB)
    @Column(updatable = false, nullable = false)
    private OffsetDateTime thoiDiemTao;

    @Setter
    private OffsetDateTime thoiDiemNop;

    @Column(insertable = false, updatable = false)
    private Long maSubtypePhanLoai;

    @Setter
    @OneToMany(mappedBy = "phieuTraLoi", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CauTraLoi> danhSachCauTraLoi;
}
