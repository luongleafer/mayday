package mayday.entities.hosobenhan;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.EmbeddedColumnNaming;

@Entity
@Table(name = "tiensubanthan")
@Getter
@Setter
public class TienSuBanThan {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long maTienSuBanThan;

    @Column(insertable = false, updatable = false)
    private Long maHoSo;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maHoSo", referencedColumnName = "maHoSo")
    private BenhAnMayDayMan benhAnMayDayMan;

    @Embedded
    @EmbeddedColumnNaming("%s")
    @JsonUnwrapped
    PersonalMedicalHistory personalMedicalHistory;

    public TienSuBanThan() {
        this.personalMedicalHistory = new PersonalMedicalHistory();
    }
}