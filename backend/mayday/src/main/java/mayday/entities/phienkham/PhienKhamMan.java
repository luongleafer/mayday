package mayday.entities.phienkham;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.EmbeddedColumnNaming;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.util.List;

@Entity
@Table(name = "phienkhamman")
@Getter
@Setter
public class PhienKhamMan {
    @Id
    private Long maPhienKham;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "maPhienKham", referencedColumnName = "maPhienKham")
    private PhienKham phienKham;

    @Column(insertable = false, updatable = false)
    private final String loaiBenhAn = "MAN";


    @Embedded
    @EmbeddedColumnNaming("%s")
    @JsonUnwrapped
    @Fetch(FetchMode.JOIN)
    private ChronicSessionInformation thongTinKhamMan;

    public ChronicSessionInformation getThongTinKhamMan() {
        return thongTinKhamMan;
    }

    public List<ChiTietTonThuongSanPhu> getTonThuongSanPhu() {
        return tonThuongSanPhu;
    }

    @OneToMany(fetch = FetchType.EAGER, mappedBy = "phienKhamMan")
    private List<ChiTietTonThuongSanPhu> tonThuongSanPhu;
}
