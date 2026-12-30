package mayday.repositories;

import mayday.entities.lesion.DotTonThuongDa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DotTonThuongDaRepository extends JpaRepository<DotTonThuongDa, Long> {

    List<DotTonThuongDa> findByBenhNhan_MaBenhNhanOrderByThoiDiemTaoDescMaDotTonThuongDaDesc(
            Long maBenhNhan
    );

    List<DotTonThuongDa> findByBenhNhan_MaBenhNhanAndBenhAnMayDayMan_MaHoSoOrderByThoiDiemTaoDescMaDotTonThuongDaDesc(
            Long maBenhNhan,
            Long maHoSo
    );

    List<DotTonThuongDa> findByBenhAnMayDayMan_MaHoSoOrderByThoiDiemTaoDescMaDotTonThuongDaDesc(
            Long maHoSo
    );
}
