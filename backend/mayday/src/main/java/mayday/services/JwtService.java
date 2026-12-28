package mayday.services;

import lombok.Setter;
import mayday.entities.TokenHetHan;
import mayday.entities.nguoi.TaiKhoan;
import mayday.repositories.TokenHetHanRepository;
import mayday.security.AccountDetails;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class JwtService {

    private final JwtEncoder encoder;

    @Setter
    private TokenHetHanRepository blacklistToken;

    public JwtService(JwtEncoder encoder) {
        this.encoder = encoder;
    }

    public String generateJwtForAccount(AccountDetails accountDetails) {
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(3600);

        TaiKhoan taiKhoan = accountDetails.getTaiKhoan();
        String role = taiKhoan.getVaiTro().getTenVaiTro();
        if ("bac_si".equals(role)) {
            role = "doctor";
        }

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("mayday")
                .issuedAt(now)
                .expiresAt(expiry)
                .subject(taiKhoan.getMaNguoi().toString())
                .claim("role", role)
                .claim("scope", role)
                // Compatibility cho frontend tách scope
                .build();
        return encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }

    public void addTokenToBlacklist(String token) {
        if (!blacklistToken.existsById(token)) {
            blacklistToken.save(new TokenHetHan(token));
        }
    }

}
