package mayday.repositories;

import mayday.entities.lesion.AnswerImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnswerImageRepository extends JpaRepository<AnswerImage, Long> {

    boolean existsByMaCauTraLoiAndTepDinhKem_MaTepDinhKem(Long maCauTraLoi, Long maTepDinhKem);

    long countByMaCauTraLoi(Long maCauTraLoi);

    List<AnswerImage> findByMaCauTraLoiOrderByCreatedAtAsc(Long maCauTraLoi);

    List<AnswerImage> findByTepDinhKem_MaTepDinhKem(Long maTepDinhKem);
}
