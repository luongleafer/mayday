package mayday;

import mayday.entities.cosovatchat.ChiNhanh;
import mayday.entities.cosovatchat.KhoaPhong;
import mayday.entities.cosovatchat.PhongKham;
import mayday.repositories.ChiNhanhRepository;
import mayday.repositories.KhoaPhongRepository;
import mayday.repositories.PhongKhamRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.util.Base64;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:facility-search-test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@WithMockUser(username = "1", roles = "admin")
@Transactional
class FacilitySearchApiTests {
    @DynamicPropertySource
    static void testKeys(DynamicPropertyRegistry properties) throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        Path directory = Files.createTempDirectory("mayday-search-test-");
        directory.toFile().deleteOnExit();
        Path publicKey = directory.resolve("public.pem"), privateKey = directory.resolve("private.pem");
        var encoder = Base64.getMimeEncoder(64, new byte[] {'\n'});
        Files.writeString(publicKey, "-----BEGIN PUBLIC KEY-----\n" + encoder.encodeToString(pair.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----\n");
        Files.writeString(privateKey, "-----BEGIN PRIVATE KEY-----\n" + encoder.encodeToString(pair.getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----\n");
        publicKey.toFile().deleteOnExit();
        privateKey.toFile().deleteOnExit();
        properties.add("mayday.public.key", () -> publicKey.toUri().toString());
        properties.add("mayday.private.key", () -> privateKey.toUri().toString());
    }

    @Autowired MockMvc mvc;
    @Autowired ChiNhanhRepository branches;
    @Autowired KhoaPhongRepository departments;
    @Autowired PhongKhamRepository rooms;

    @BeforeEach
    void fixtures() {
        var branch = new ChiNhanh();
        branch.updateDetails("Đông Anh", "12 Nguyễn Trãi", "0901234567", true);
        branch = branches.saveAndFlush(branch);
        var longer = new ChiNhanh();
        longer.updateDetails("Đông Anh Minh", "45 Trần Phú", "0907654321", true);
        branches.saveAndFlush(longer);
        var department = departments.saveAndFlush(new KhoaPhong("Da liễu", "CHUYEN_KHOA", "Khám chuyên khoa", branch));
        rooms.saveAndFlush(new PhongKham("Phòng khám 101", "Tiếp nhận", department));
        rooms.saveAndFlush(new PhongKham("Phòng độc lập", "Chưa gán khoa", null));
    }

    @Test
    void ranksBeforeLimitingAndPreservesResponseEnvelopeAndLegacyAlias() throws Exception {
        mvc.perform(get("/api/v1/search/facilities").param("q", "DONG anh").param("limit", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].name").value("Đông Anh"))
                .andExpect(jsonPath("$.data[0].type").value("branches"))
                .andExpect(jsonPath("$.data[0].path", containsString("/branches/")));
        mvc.perform(get("/api/search/facilities").param("q", "dnog"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(4)));
    }

    @Test
    void searchesNamesAndParentContextWithoutConfusingPhoneNumbers() throws Exception {
        mvc.perform(get("/api/v1/search/facilities").param("q", "da lieu dong anh").param("limit", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].type").value("departments"))
                .andExpect(jsonPath("$.data[0].name").value("Da liễu"))
                .andExpect(jsonPath("$.data[0].context", containsString("Đông Anh")));
        mvc.perform(get("/api/v1/search/facilities").param("q", "0901234567"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(1)));
        mvc.perform(get("/api/v1/search/facilities").param("q", "0901234568"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void handlesEmptyQueriesAndRejectsInvalidInputs() throws Exception {
        for (String keyword : new String[] {"", "   ", "!!!"}) {
            mvc.perform(get("/api/v1/search/facilities").param("q", keyword))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(0)));
        }
        for (String limit : new String[] {"0", "21", "-1", "oops"}) {
            mvc.perform(get("/api/v1/search/facilities").param("q", "dong").param("limit", limit))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/v1/search/facilities").param("q", "a".repeat(121)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("1004"));
        mvc.perform(get("/api/v1/search/facilities")).andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "doctor")
    void deniesRolesWithoutFacilityAccess() throws Exception {
        mvc.perform(get("/api/v1/search/facilities").param("q", "dong"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithAnonymousUser
    void requiresAuthentication() throws Exception {
        mvc.perform(get("/api/v1/search/facilities").param("q", "dong"))
                .andExpect(status().isUnauthorized());
    }
}
