package campustrade;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

record Message(LocalDateTime time, String source, Role role, String mode, String text) {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    static Message now(String source, Role role, String mode, String text) {
        return new Message(LocalDateTime.now(), source, role, mode, text);
    }

    String line() {
        return time.format(FORMAT) + " | " + source + " | " + role.label() + " | " + mode + " | " + text;
    }
}
