package mayday.repositories;

import mayday.entities.ChuKyTheoDoiUAS7;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ChuKyTheoDoiUAS7Repository extends JpaRepository<ChuKyTheoDoiUAS7, Long> {
    List<ChuKyTheoDoiUAS7> findByMaBenhNhanOrderByNgayBatDauDesc(Long maBenhNhan);

    Optional<ChuKyTheoDoiUAS7> findByMaChuKyAndMaBenhNhan(Long maChuKy, Long maBenhNhan);

    boolean existsByMaBenhNhanAndNgayBatDauLessThanEqualAndNgayKetThucGreaterThanEqual(
            Long maBenhNhan,
            LocalDate ngayKetThuc,
            LocalDate ngayBatDau
    );

    Optional<ChuKyTheoDoiUAS7> findFirstByMaBenhNhanAndNgayBatDauLessThanEqualAndNgayKetThucGreaterThanEqualOrderByNgayBatDauDesc(
            Long maBenhNhan,
            LocalDate scoreDateForStart,
            LocalDate scoreDateForEnd
    );
}
