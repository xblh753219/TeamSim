package campustrade;

import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

final class MeetingConsole {
    private static final Pattern MENTION = Pattern.compile("@(R[0-9]+)(?![a-zA-Z0-9])", Pattern.CASE_INSENSITIVE);
    private static final String GUIDE = "直接打字或 /say 发言，/voice 语音，@R01 点名，/mention R01 指定下一位，"
            + "/switch R01 换岗，/summary 预览纪要，/end 保存结束。以“结论：”或“待办：”开头可记入纪要。"
            + "\n可同时点名两人，例如 @R07 @R02 你们分别怎么看？";
    private final BufferedReader in;
    private final PrintWriter out;
    private final MeetingRepository repository;
    private final VoiceService voice;
    private final Meeting meeting;
    private LlmClient client;
    private Path file;
    private final List<String> pending = new ArrayList<>();

    MeetingConsole(BufferedReader in, PrintWriter out, MeetingRepository repository, VoiceService voice,
                   LlmClient client, Meeting meeting) {
        this.in = in;
        this.out = out;
        this.repository = repository;
        this.voice = voice;
        this.client = client;
        this.meeting = meeting;
    }

    void run() throws IOException {
        out.println(meeting.type().title());
        out.println(meeting.type().context());
        out.println("你是" + meeting.userRole().label() + "。模式：" + (client instanceof MockLlmClient ? "离线 Mock" : "HTTP"));
        out.println(GUIDE);
        Role requested = null;
        int rounds = 0;
        while (true) {
            out.println("请发言（已完成 " + rounds + " 轮 · " + meeting.userRole().label() + " · /help 帮助 · /end 结束）：");
            String line = in.readLine();
            if (line == null) break;
            line = line.strip();
            if (line.equals("/end") || line.equals("/quit")) break;
            if (line.equals("/help")) { out.println(GUIDE); continue; }
            if (line.equals("/summary")) {
                out.println("会议纪要预览 · 已完成 " + rounds + " 轮");
                out.println(meeting.summary());
                continue;
            }
            String[] command = line.split("\\s+", 2);
            if (command[0].equals("/switch") || command[0].equals("/mention")) {
                Role target = Role.byId(command.length == 2 ? command[1] : "");
                if (target == null || target == meeting.userRole()) {
                    out.println("请输入其他岗位的编号 R01–R07，可输入 /help 查看用法。");
                } else if (command[0].equals("/mention")) {
                    requested = target;
                    out.println("下轮优先请" + target.label() + "回应。");
                } else {
                    out.println("确认切换至" + target.label() + "？输入 y 确认，其他输入取消。");
                    if ("y".equalsIgnoreCase(String.valueOf(in.readLine()).strip())) {
                        openLog();
                        save(meeting.switchTo(target).line());
                        requested = null;
                        out.println("已切换为" + target.label());
                    } else out.println("已取消切换。");
                }
                continue;
            }
            boolean spoken = line.equals("/voice");
            if (spoken) {
                out.println("请对默认麦克风说话，等待开口 8 秒。");
                try { line = voice.listen(); }
                catch (VoiceException e) { out.println(e.getMessage() + " 可继续打字。"); continue; }
                out.println("识别文字：" + line);
            } else if (command[0].equals("/say") && command.length == 2) {
                line = command[1];
            } else if (line.isBlank() || line.startsWith("/")) {
                out.println("请输入文字或 /help 查看命令。");
                continue;
            }
            List<Role> speakers = selectSpeakers(line, requested);
            if (speakers.isEmpty()) continue;
            requested = null;
            openLog();
            Message user = Message.now("用户", meeting.userRole(), spoken ? "VOICE" : "TEXT", line);
            save(user.line());
            // 两位同事共享轮前上下文，当前问题由 respond 单独传入。
            var replies = new ArrayList<Message>();
            for (Role speaker : speakers) {
                Message reply = respond(speaker, line, spoken);
                replies.add(reply);
                save(reply.line());
            }
            meeting.add(user);
            replies.forEach(meeting::add);
            rounds++;
        }
        if (rounds == 0 && file == null && pending.isEmpty()) {
            out.println("会议结束，本场没有发言。");
            return;
        }
        String summary = meeting.summary();
        out.println(summary);
        save(summary);
        if (pending.isEmpty()) out.println("已保存 " + rounds + " 轮会议：" + file.toAbsolutePath());
        else {
            out.println("以下内容未能存盘，请复制保存：");
            pending.forEach(out::println);
        }
    }

    private List<Role> selectSpeakers(String line, Role requested) {
        var mention = MENTION.matcher(line);
        var speakers = new ArrayList<Role>(2);
        while (mention.find()) {
            Role role = Role.byId(mention.group(1));
            if (role == null || role == meeting.userRole()) {
                out.println("请 @ 其他岗位的有效编号，再发送发言。");
                return List.of();
            }
            if (speakers.contains(role)) continue;
            if (speakers.size() == 2) {
                out.println("每轮最多点名两位同事，请减少人数后重新发送。");
                return List.of();
            }
            speakers.add(role);
        }
        if (speakers.isEmpty()) speakers.add(meeting.speaker(requested));
        return speakers;
    }

    private Message respond(Role speaker, String line, boolean spoken) {
        String answer;
        try {
            answer = client.respond(meeting, speaker, line);
        } catch (TeamSimException e) {
            out.println(e.getMessage() + " 本场已转入离线 Mock。");
            var fallback = new MockLlmClient();
            client = fallback;
            answer = fallback.respond(meeting, speaker, line);
        }
        out.println(speaker.label() + "：" + answer);
        boolean played = false;
        if (spoken) {
            try {
                voice.speak(answer);
                played = true;
            } catch (VoiceException e) {
                out.println(e.getMessage() + " 回复已显示，可继续打字。");
            }
        }
        return Message.now(client instanceof MockLlmClient ? "Mock" : "HTTP",
                speaker, played ? "VOICE" : "TEXT", answer);
    }

    private void openLog() {
        if (file != null) return;
        try { file = repository.start(meeting); }
        catch (IOException e) { out.println("无法创建会议文件，请检查 records 目录写入权限。"); }
    }

    private void save(String line) {
        pending.add(line);
        if (file == null) openLog();
        if (file == null) return;
        try {
            repository.append(file, String.join(System.lineSeparator(), pending));
            pending.clear();
        } catch (IOException e) {
            out.println("存档失败，内容暂存在内存，请检查 records 写入权限。");
        }
    }
}
