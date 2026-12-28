package mayday.entities.bieumaukham;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

/**
 * Biểu diễn các lựa chọn đã chọn của một câu trả lời loại {@code CHON_NHIEU}.
 * Ứng với bảng {@code cautraloiluachon}.
 */
@Entity
@Table(name = "cautraloiluachon")
@Getter
@NoArgsConstructor
public class CauTraLoiLuaChon {

    @Setter
    @EmbeddedId
    private CauTraLoiLuaChonId id = new CauTraLoiLuaChonId();

    @Setter
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @MapsId("maCauTraLoi")
    @JoinColumn(name = "maCauTraLoi", referencedColumnName = "maCauTraLoi", nullable = false)
    private CauTraLoi cauTraLoi;

    @Column(insertable = false, updatable = false, nullable = false)
    private Long maCauHoi;

    @Setter
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "maCauHoi", referencedColumnName = "maCauHoi", nullable = false)
    private CauHoi cauHoi;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    @ColumnDefault("'CHON_NHIEU'")
    private LoaiCauHoiType loaiCauHoi = LoaiCauHoiType.CHON_NHIEU;

    @Setter
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @MapsId("maLuaChon")
    @JoinColumn(name = "maLuaChon", referencedColumnName = "maLuaChon", nullable = false)
    private LuaChon luaChon;

    public CauTraLoiLuaChon(CauTraLoi cauTraLoi, LuaChon luaChon) {
        this.cauTraLoi = cauTraLoi;
        this.luaChon = luaChon;
        if (cauTraLoi != null && cauTraLoi.getCauHoi() != null) {
            this.cauHoi = cauTraLoi.getCauHoi();
        } else if (luaChon != null) {
            this.cauHoi = luaChon.getCauHoi();
        }
        this.loaiCauHoi = LoaiCauHoiType.CHON_NHIEU;
        if (cauTraLoi != null && luaChon != null) {
            this.id = new CauTraLoiLuaChonId(cauTraLoi.getMaCauTraLoi(), luaChon.getMaLuaChon());
        }
    }

    @PrePersist
    private void prePersist() {
        if (loaiCauHoi == null) {
            loaiCauHoi = LoaiCauHoiType.CHON_NHIEU;
        }
        if (cauHoi == null) {
            if (cauTraLoi != null && cauTraLoi.getCauHoi() != null) {
                cauHoi = cauTraLoi.getCauHoi();
            } else if (luaChon != null && luaChon.getCauHoi() != null) {
                cauHoi = luaChon.getCauHoi();
            }
        }
    }
}
