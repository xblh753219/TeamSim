package campustrade;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Properties;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class AccountStore {
    static final String DEMO_NAME = "demo";
    static final String DEMO_PASSWORD = "Java@2026";
    private static final int ITERATIONS = 600_000;
    private final Path directory;
    private final Path file;

    AccountStore(Path directory) throws IOException {
        this.directory = Files.createDirectories(directory);
        file = directory.resolve("users.properties");
        if (Files.notExists(file)) register(DEMO_NAME, DEMO_PASSWORD.toCharArray());
    }

    boolean register(String name, char[] password) throws IOException {
        // Serialize writers so two running consoles cannot overwrite each other's registrations.
        try (var channel = FileChannel.open(directory.resolve("users.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             var lock = channel.lock()) {
            Properties users = readUsers();
            if (users.containsKey(name)) return false;
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            var encoder = Base64.getEncoder();
            users.setProperty(name, encoder.encodeToString(salt) + ":" +
                    encoder.encodeToString(hash(password, salt)));
            Path temp = Files.createTempFile(directory, "users-", ".tmp");
            try {
                try (var output = Files.newOutputStream(temp)) {
                    users.store(output, "PBKDF2-HMAC-SHA256, 600000 iterations, salt:hash");
                }
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
            return true;
        }
    }

    boolean matches(String name, char[] password) throws IOException {
        String value = readUsers().getProperty(name);
        if (value == null) return false;
        String[] fields = value.split(":", -1);
        if (fields.length != 2) throw new IOException("账号记录格式错误");
        try {
            var decoder = Base64.getDecoder();
            byte[] salt = decoder.decode(fields[0]);
            byte[] expected = decoder.decode(fields[1]);
            if (salt.length != 16 || expected.length != 32) throw new IOException("账号记录长度错误");
            return MessageDigest.isEqual(expected, hash(password, salt));
        } catch (IllegalArgumentException e) {
            throw new IOException("账号记录编码错误", e);
        }
    }

    private Properties readUsers() throws IOException {
        var users = new Properties();
        if (Files.notExists(file)) return users;
        try (var input = Files.newInputStream(file)) {
            users.load(input);
        } catch (IllegalArgumentException e) {
            throw new IOException("账号文件格式错误", e);
        }
        return users;
    }

    private static byte[] hash(char[] password, byte[] salt) {
        var spec = new PBEKeySpec(password, salt, ITERATIONS, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("当前 Java 环境无法计算密码哈希", e);
        } finally {
            spec.clearPassword();
        }
    }
}
