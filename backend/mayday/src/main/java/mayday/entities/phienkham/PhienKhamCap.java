package mayday.entities.phienkham;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.EmbeddedColumnNaming;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.util.List;

@Entity
@Table(name = "phienkhamcap")
@Getter
@Setter
public class PhienKhamCap {

    @Id
    private Long maPhienKham;

    @OneToOne(optional = false)
    @JoinColumn(name = "maPhienKham", referencedColumnName = "maPhienKham")
    PhienKham phienKham;

    @Column(insertable = false, updatable = false)
    private final String loaiBenhAn = "CAP";


    @Embedded
    @EmbeddedColumnNaming("%s")
    @JsonUnwrapped
    @Fetch(FetchMode.JOIN)
    private AcuteSessionInformation thongTinKhamCap;

    @OneToMany(fetch = FetchType.EAGER, mappedBy = "phienKhamCap")
    @JsonIgnore
    private List<ChiTietTonThuongCapTinh> tonThuongCapTinh;

    @JsonIgnore
    public AcuteSessionInformation getThongTinKhamCap() {
        return thongTinKhamCap;
    }

    @JsonIgnore
    public List<ChiTietTonThuongCapTinh> getTonThuongCapTinh() {
        return tonThuongCapTinh;
    }
}
