package mayday.entities.lab;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "chitietphieuxetnghiem")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LabRequestItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_chi_tiet_xn")
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_phieu_xet_nghiem", nullable = false)
    private LabRequest labRequest;

    @Column(name = "ten_xet_nghiem", nullable = false)
    private String testName;

    @Column(name = "mo_ta", columnDefinition = "text")
    private String description;

    @Builder.Default
    @Column(name = "thoi_diem_tao", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @OneToOne(mappedBy = "labRequestItem", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private LabResult result;
}
