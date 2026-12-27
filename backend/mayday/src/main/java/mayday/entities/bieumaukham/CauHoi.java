package mayday.entities.bieumaukham;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcType;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.util.List;

@Entity
@Table(name = "cauhoi")
@Getter
public class CauHoi {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long maCauHoi;

    @Column(insertable = false, updatable = false)
    private Long maMau;

    @Column(insertable = false, updatable = false)
    private Long maPhan;

    @Setter
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "maPhan", referencedColumnName = "maPhan", nullable = false),
            @JoinColumn(name = "maMau", referencedColumnName = "maMau", nullable = false)
    })
    private PhanMau phanMau;

    @Setter
    @Column(length = 50)
    private String maCode;

    @Setter
    private String noiDung;

    @Setter
    @Enumerated(value = EnumType.STRING)
    private LoaiCauHoiType loaiCauHoi;

    @Setter
    private Boolean batBuoc;

    @Setter
    private Integer thuTu;

    @Setter
    @Column(length = 30)
    private String donVi;

    @Setter
    private BigDecimal giaTriNhoNhat;

    @Setter
    private BigDecimal giaTriLonNhat;

    @Column(insertable = false, updatable = false)
    private Long maCauHoiCha;

    @Setter
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maCauHoiCha", referencedColumnName = "maCauHoi")
    private CauHoi cauHoiCha;

    @Setter
//    @Convert(converter = DieuKienHienThiConverter.class)
    @JdbcTypeCode(SqlTypes.JSON)
    DisplayCondition dieuKienHienThi;

    @Setter
    @OneToMany(mappedBy = "cauHoi", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("thuTu ASC")
    List<LuaChon> danhSachLuaChon;
}
