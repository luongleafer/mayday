package mayday.repositories;

import mayday.entities.xetnghiem.PhieuYeuCauXetNghiem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PhieuYeuCauXetNghiemRepository extends JpaRepository<PhieuYeuCauXetNghiem, Long> {
    List<PhieuYeuCauXetNghiem> findByMaHoSoOrderByThoiDiemTaoDesc(Long maHoSo);
}
