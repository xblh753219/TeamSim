package campustrade;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.*;

final class WindowsVoiceService implements VoiceService {
    public String listen() throws VoiceException { return invoke("listen", "", Duration.ofSeconds(22)); }

    public void speak(String words) throws VoiceException { invoke("speak", words, Duration.ofSeconds(60)); }

    private String invoke(String mode, String words, Duration limit) throws VoiceException {
        Process process;
        try {
            process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                    "-ExecutionPolicy", "Bypass", "-File", "voice.ps1", mode).redirectErrorStream(true).start();
        } catch (IOException e) {
            throw new VoiceException("语音服务无法启动，请检查 Windows PowerShell 和 voice.ps1。");
        }
        // Drain the pipe while synthesis or recognition is running, and bound the entire call.
        var worker = Executors.newSingleThreadExecutor();
        var result = worker.submit(() -> {
            try (var input = process.getOutputStream()) { input.write(words.getBytes(StandardCharsets.UTF_8)); }
            try (var output = process.getInputStream()) { return new String(output.readAllBytes(), StandardCharsets.UTF_8).strip(); }
        });
        try {
            if (!process.waitFor(limit.toMillis(), TimeUnit.MILLISECONDS)) throw new VoiceException("语音服务超时。");
            String output = result.get(2, TimeUnit.SECONDS);
            if (process.exitValue() != 0) throw new VoiceException(output.isEmpty() ? "语音设备不可用。" : output);
            if (mode.equals("listen") && output.isEmpty()) throw new VoiceException("未识别到发言。");
            return output;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new VoiceException("语音服务已中断。");
        } catch (ExecutionException | TimeoutException e) {
            throw new VoiceException("语音服务读写失败。");
        } finally {
            process.destroyForcibly();
            worker.shutdownNow();
        }
    }
}
