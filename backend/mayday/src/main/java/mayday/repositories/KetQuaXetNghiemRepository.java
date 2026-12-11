package mayday.repositories;

import mayday.entities.xetnghiem.KetQuaXetNghiem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface KetQuaXetNghiemRepository extends JpaRepository<KetQuaXetNghiem, Long> {
    Optional<KetQuaXetNghiem> findByChiTietPhieuXetNghiem_MaChiTietXn(Long maChiTietXn);
}
