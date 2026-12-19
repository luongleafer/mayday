package mayday.repositories;

import mayday.entities.lesion.DotTonThuongDa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DotTonThuongDaRepository extends JpaRepository<DotTonThuongDa, Long> {
}
