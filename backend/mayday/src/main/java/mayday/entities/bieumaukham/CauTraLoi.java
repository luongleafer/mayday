package mayday.entities.bieumaukham;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CurrentTimestamp;
import org.hibernate.annotations.SourceType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Biểu diễn một câu trả lời cho một câu hỏi thuộc một phiếu trả lời.
 * Giá trị nằm ở đúng một cột theo loại câu hỏi (câu {@code CHON_NHIEU} lưu ở {@code cautraloiluachon}).
 * Ứng với bảng {@code cautraloi}.
 */
@Entity
@Table(name = "cautraloi",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"maPhieu", "maCauHoi"}),
                @UniqueConstraint(columnNames = {"maCauTraLoi", "maCauHoi", "loaiCauHoi"})
        }
)
@Getter
@NoArgsConstructor
public class CauTraLoi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long maCauTraLoi;

    @Column(insertable = false, updatable = false, nullable = false)
    private Long maPhieu;

    @Setter
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "maPhieu", referencedColumnName = "maPhieu", nullable = false)
    private PhieuTraLoi phieuTraLoi;

    @Column(insertable = false, updatable = false, nullable = false)
    private Long maMau;

    @Column(insertable = false, updatable = false, nullable = false)
    private Long maCauHoi;

    @Column(length = 20, insertable = false, updatable = false, nullable = false)
    @Enumerated(EnumType.STRING)
    private LoaiCauHoiType loaiCauHoi;

    @Setter
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "maCauHoi", referencedColumnName = "maCauHoi", nullable = false),
            @JoinColumn(name = "maMau", referencedColumnName = "maMau", nullable = false),
            @JoinColumn(name = "loaiCauHoi", referencedColumnName = "loaiCauHoi", nullable = false)
    })
    private CauHoi cauHoi;

    @Setter
    private String giaTriChu;

    @Setter
    private BigDecimal giaTriSo;

    @Setter
    private LocalDate giaTriNgay;

    @Setter
    private Boolean giaTriCoKhong;

    @Column(insertable = false, updatable = false)
    private Long maLuaChon;

    @Setter
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maLuaChon", referencedColumnName = "maLuaChon")
    private LuaChon luaChon;

    @CurrentTimestamp(source = SourceType.DB)
    @Column(nullable = false)
    private OffsetDateTime thoiDiemCapNhat;

    @Setter
    @OneToMany(mappedBy = "cauTraLoi", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CauTraLoiLuaChon> danhSachLuaChon;
}
