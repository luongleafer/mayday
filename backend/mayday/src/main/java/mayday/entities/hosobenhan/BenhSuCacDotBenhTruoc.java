package mayday.entities.hosobenhan;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.EmbeddedColumnNaming;

@Entity
@Table(name = "benhsucacdotbenhtruoc")
@Getter
@Setter
public class BenhSuCacDotBenhTruoc {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long maTienSu;

    @Column(insertable = false, updatable = false)
    private Long maHoSo;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maHoSo", referencedColumnName = "maHoSo")
    @Setter
    private BenhAnMayDayMan benhAnMayDayMan;


    @Embedded
    @EmbeddedColumnNaming("%s")
    @JsonUnwrapped
    ClinicHistoryDetail clinicHistoryDetail;

    public BenhSuCacDotBenhTruoc() {
        this.clinicHistoryDetail = new ClinicHistoryDetail();
    }

}