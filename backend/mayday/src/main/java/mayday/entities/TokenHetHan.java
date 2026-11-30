package mayday.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "tokenhethan")
@NoArgsConstructor
public class TokenHetHan {

    @Id
    String token;

    public TokenHetHan(String token) {
        this.token = token;
    }
}
