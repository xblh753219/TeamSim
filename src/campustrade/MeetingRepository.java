package campustrade;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class MeetingRepository {
    private final Path directory;

    MeetingRepository(Path directory) { this.directory = directory; }

    Path start(Meeting meeting) throws IOException {
        Files.createDirectories(directory);
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path file = Files.createTempFile(directory, "meeting_" + stamp + "_", ".txt");
        Files.writeString(file, meeting.type().title() + "\n参会账号：" + meeting.account().name()
                + "\n" + meeting.type().context() + "\n初始角色：" + meeting.initialRole().label() + "\n");
        return file;
    }

    void append(Path file, String text) throws IOException {
        Files.writeString(file, text + System.lineSeparator(), StandardOpenOption.APPEND);
    }

    List<Path> history(User account) throws IOException {
        var result = new ArrayList<Path>();
        if (Files.notExists(directory)) return result;
        try (var files = Files.list(directory)) {
            for (Path file : files.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".txt")).toList()) {
                try (var reader = Files.newBufferedReader(file)) {
                    String title = reader.readLine();
                    if (title == null || !title.startsWith("CampusTrade v1.0 ")) continue;
                    // Earlier releases placed the owner on line two or three.
                    String second = reader.readLine();
                    String third = reader.readLine();
                    String owner = "参会账号：" + account.name();
                    if (owner.equals(second) || (second != null && !second.startsWith("参会账号：") && owner.equals(third))) result.add(file);
                }
            }
        }
        result.sort(Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed());
        return result;
    }
}
