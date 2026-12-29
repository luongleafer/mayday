package mayday.repositories;

import mayday.entities.phienkham.PhienKham;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

public interface PhienKhamRepository extends CrudRepository<PhienKham, Long> {
    boolean existsByMaHoSoAndMaBacSi(Long maHoSo, Long maBacSi);

    boolean existsByMaHoSo(Long maHoSo);

    List<PhienKham> findByMaHoSo(Long maHoSo);

    @Query("select s from PhienKham s join fetch s.hoSoBenhAn join fetch s.hoSoBenhAn.mauBanDau")
    Optional<PhienKham> loadPhienKhamById(Long id);

    @Query("select s from PhienKham s join fetch s.hoSoBenhAn where s.maHoSo = :recordId order by s.maPhienKham limit 1")
    Optional<PhienKham> getPhienKhamByMaHoSo(Long recordId);

    Integer countByMaHoSo(Long maHoSo);

    boolean existsByMaPhienKhamAndMaHoSoAndMaBacSi(Long aLong, Long aLong1, Long doctorId);

    boolean existsByMaPhienKhamAndMaBacSi(Long aLong, Long doctorId);
}
