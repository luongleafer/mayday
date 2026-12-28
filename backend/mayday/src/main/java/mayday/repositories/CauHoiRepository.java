package mayday.repositories;

import jakarta.persistence.QueryHint;
import mayday.entities.bieumaukham.CauHoi;
import org.hibernate.jpa.HibernateHints;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CauHoiRepository extends JpaRepository<CauHoi, Long> {
    @Query("""
            select q from CauHoi q
            join q.phanMau p
            left join fetch q.cauHoiCha
            left join fetch q.danhSachLuaChon
            where p.maMau = :templateId
            order by p.thuTu, q.thuTu
            """)
    @QueryHints(@QueryHint(name = HibernateHints.HINT_READ_ONLY, value = "true"))
    List<CauHoi> findQuestionsWithOptionsByTemplateId(@Param("templateId") Long templateId);
}
