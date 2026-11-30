package mayday.entities.prescription;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "chitietdonthuoc")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrescriptionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_chi_tiet_don_thuoc")
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_don_thuoc", nullable = false)
    private Prescription prescription;

    @Column(name = "ten_thuoc", nullable = false)
    private String medicineName;

    @Column(name = "lieu_dung")
    private String dosage;

    @Column(name = "tan_suat")
    private String frequency;

    @Column(name = "thoi_gian_dung")
    private String duration;

    @Column(name = "huong_dan_su_dung", columnDefinition = "text")
    private String instruction;

    @Builder.Default
    @Column(name = "thoi_diem_tao", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();
}
