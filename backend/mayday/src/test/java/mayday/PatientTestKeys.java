package mayday;

import java.nio.file.Files;
import java.security.KeyPairGenerator;
import java.util.Base64;
import org.springframework.test.context.DynamicPropertyRegistry;

/** Temporary signing keys for isolated patient API tests. */
final class PatientTestKeys {
    private PatientTestKeys() {}

    static void register(DynamicPropertyRegistry properties) throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        var directory = Files.createTempDirectory("mayday-patient-test-");
        directory.toFile().deleteOnExit();
        var publicKey = directory.resolve("public.pem");
        var privateKey = directory.resolve("private.pem");
        var encoder = Base64.getMimeEncoder(64, new byte[] {'\n'});
        Files.writeString(publicKey, "-----BEGIN PUBLIC KEY-----\n" + encoder.encodeToString(pair.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----\n");
        Files.writeString(privateKey, "-----BEGIN PRIVATE KEY-----\n" + encoder.encodeToString(pair.getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----\n");
        publicKey.toFile().deleteOnExit();
        privateKey.toFile().deleteOnExit();
        properties.add("mayday.public.key", () -> publicKey.toUri().toString());
        properties.add("mayday.private.key", () -> privateKey.toUri().toString());
    }
}
