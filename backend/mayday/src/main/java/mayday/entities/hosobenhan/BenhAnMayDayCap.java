package mayday.entities.hosobenhan;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.*;

import java.time.Duration;
import java.time.OffsetDateTime;

@Entity
@Table(name = "benhanmaydaycap")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BenhAnMayDayCap {

    @Id
    @Column(insertable = false, updatable = false)
    private Long maHoSo;

    @Embedded
    @EmbeddedColumnNaming("%s")
    @JsonUnwrapped
    @Fetch(FetchMode.JOIN)
    private AcuteRecordInformation acuteRecordInformation = new AcuteRecordInformation();

    @Column(updatable = false, insertable = false)
    @ColumnDefault("'CAP'")
    private String loaiBenhAn;

    @OneToOne(optional = false)
    @JoinColumn(name = "maHoSo", referencedColumnName = "maHoSo")
    private HoSoBenhAn hoSoBenhAn;


    @CurrentTimestamp(source = SourceType.DB)
    @Column(nullable = false)
    private OffsetDateTime thoiDiemCapNhat;


    @OneToOne(mappedBy = "benhAnMayDayCap", fetch = FetchType.EAGER)
    private TinhTrangNhiemTrung tinhTrangNhiemTrung;

    public InfectionStatus getInfectionStatus() {
        return tinhTrangNhiemTrung != null ? tinhTrangNhiemTrung.getInfectionStatus() : null;
    }


}