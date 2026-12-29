package mayday.repositories;

import lombok.RequiredArgsConstructor;
import mayday.dto.AnswerImageContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AnswerContextRepository {

    private final JdbcTemplate jdbcTemplate;

    public Optional<AnswerImageContext> findAnswerContext(Long answerId) {
        return findAnswerContext(answerId, false);
    }

    public Optional<AnswerImageContext> findAnswerContextForUpdate(Long answerId) {
        return findAnswerContext(answerId, true);
    }

    private Optional<AnswerImageContext> findAnswerContext(Long answerId, boolean lockAnswer) {
        String lockClause = lockAnswer ? " FOR UPDATE OF c" : "";
        return jdbcTemplate.query("""
                        SELECT p.ma_nguoi_tra_loi, p.ma_ho_so, c.ma_cau_hoi, p.ma_phien_kham
                        FROM public.cautraloi c
                        JOIN public.phieutraloi p ON p.ma_phieu = c.ma_phieu
                        WHERE c.ma_cau_tra_loi = ?
                        """ + lockClause,
                resultSet -> resultSet.next()
                        ? Optional.of(new AnswerImageContext(
                                resultSet.getObject("ma_nguoi_tra_loi", Long.class),
                                resultSet.getObject("ma_ho_so", Long.class),
                                resultSet.getObject("ma_cau_hoi", Long.class),
                                resultSet.getObject("ma_phien_kham", Long.class)))
                        : Optional.empty(),
                answerId);
    }
}
