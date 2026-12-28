package mayday.repositories;

import mayday.entities.lesion.TepDinhKem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TepDinhKemRepository extends JpaRepository<TepDinhKem, Long> {
}
