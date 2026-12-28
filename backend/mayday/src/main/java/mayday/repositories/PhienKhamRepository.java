package mayday.repositories;

import mayday.entities.phienkham.PhienKham;
import mayday.dto.responses.PatientVisitResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

public interface PhienKhamRepository extends CrudRepository<PhienKham, Long> {
    boolean existsByMaHoSoAndMaBacSi(Long maHoSo, Long maBacSi);

    boolean existsByMaHoSo(Long maHoSo);

    List<PhienKham> findByMaHoSo(Long maHoSo);

    @Query("select s from PhienKham s join fetch s.hoSoBenhAn join fetch s.hoSoBenhAn.mauBanDau where s.maPhienKham = :id")
    Optional<PhienKham> loadPhienKhamById(Long id);

    @Query("select s from PhienKham s join fetch s.hoSoBenhAn where s.maHoSo = :recordId order by s.maPhienKham limit 1")
    Optional<PhienKham> getPhienKhamByMaHoSo(Long recordId);

    Integer countByMaHoSo(Long maHoSo);
    String VISIT_PROJECTION = """
            select new mayday.dto.responses.PatientVisitResponse(
                p.maPhienKham, h.maHoSo, h.maBenhNhan, p.maBacSi, doctor.hoTen, p.loaiBenhAn,
                p.ngayKham, p.lanKhamThu, p.tomTatBuoiKham, p.danDo, p.ngayHenTaiKham
            )
            from PhienKham p
            join p.hoSoBenhAn h
            left join p.bacSi staff
            left join staff.nguoi doctor
            """;

    @Query(VISIT_PROJECTION + """
            where h.maBenhNhan = :patientId
            order by p.ngayKham desc, p.maPhienKham desc
            """)
    List<PatientVisitResponse> findPatientVisits(@Param("patientId") long patientId, Pageable pageable);

    @Query(VISIT_PROJECTION + "where p.maPhienKham = :sessionId")
    Optional<PatientVisitResponse> findVisitDetail(@Param("sessionId") long sessionId);

}