package mayday.entities.bieumaukham;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "luachon")
@Getter
public class LuaChon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long maLuaChon;

    @Column(insertable = false, updatable = false)
    private Long maCauHoi;

    @Column(length = 20, updatable = false, insertable = false)
    @Enumerated(EnumType.STRING)
    private LoaiCauHoiType loaiCauHoi;

    @Setter
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "maCauHoi", referencedColumnName = "maCauHoi", nullable = false),
            @JoinColumn(name = "loaiCauHoi", referencedColumnName = "loaiCauHoi", nullable = false)
    })
    private CauHoi cauHoi;

    @Setter
    @Column(length = 50)
    private String maCode;

    @Setter
    private String noiDung;

    @Setter
    private Integer thuTu;
}
