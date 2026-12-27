package mayday.repositories;

import mayday.entities.lesion.ViTriTonThuong;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ViTriTonThuongRepository extends JpaRepository<ViTriTonThuong, Long> {

    List<ViTriTonThuong> findByDotTonThuongDa_MaDotTonThuongDaOrderByThoiDiemTaoAscMaViTriTonThuongAsc(
            Long maDotTonThuongDa
    );
}
