package mayday.entities.hosobenhan;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.EmbeddedColumnNaming;

import java.math.BigDecimal;

@Entity
@Table(name = "tinhtrangnhiemtrung")
public class TinhTrangNhiemTrung {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long maTinhTrangNhiemTrung;

    @Column(insertable = false, updatable = false)
    private Long maHoSo;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maHoSo", referencedColumnName = "maHoSo")
    @Setter
    private BenhAnMayDayCap benhAnMayDayCap;

    @Embedded
    @EmbeddedColumnNaming("%s")
    @Getter
    @Setter
    InfectionStatus infectionStatus;

    public TinhTrangNhiemTrung() {
        this.infectionStatus = new InfectionStatus();
    }
}