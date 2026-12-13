package mayday.repositories;

import mayday.entities.TokenHetHan;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TokenHetHanRepository extends CrudRepository<TokenHetHan, String> {

}

