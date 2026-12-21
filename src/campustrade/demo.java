package campustrade;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public class demo {
    private record Login(User account, boolean offline) {}

    private static final String MENU = """
            ==============================================
              TeamSim · 软件开发团队模拟系统（命令行版）
            ==============================================
              [1] 登录    [2] 注册    [3] 演示账号
              [4] Mock 模式体验       [0] 退出
            """;

    public static void main(String[] args) {
        Console console = System.console();
        var in = new BufferedReader(console == null
                ? new InputStreamReader(System.in, StandardCharsets.UTF_8) : console.reader());
        var out = console == null
                ? new PrintWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8), true)
                : console.writer();
        try {
            var accounts = new AccountStore(Path.of("data"));
            while (true) {
                Login login = signIn(accounts, console, in, out);
                if (login == null) break;
                out.println("[系统] 登录成功。当前项目：CampusTrade v1.0");
                var repository = new MeetingRepository(Path.of("records"));
                var account = login.account();
                Role user = chooseRole(in, out, repository, account);
                if (user == null) break;
                MeetingType meeting = chooseMeeting(in, out);
                if (meeting == null) break;
                LlmClient client;
                try { client = login.offline() ? new MockLlmClient() : HttpLlmClient.configured(); }
                catch (IOException | TeamSimException | IllegalArgumentException e) {
                    out.println("接口配置无法使用，请检查 config.properties。本场使用离线 Mock。");
                    client = new MockLlmClient();
                }
                new MeetingConsole(in, out, repository, new WindowsVoiceService(), client,
                        new Meeting(meeting, account, user)).run();
                out.println("本次会话已退出登录。");
            }
        } catch (IOException e) {
            out.println("读写失败，请检查输入以及 data、records 目录的访问权限：" + e.getMessage());
            System.exit(1);
        }
    }

    private static Login signIn(AccountStore accounts, Console console, BufferedReader in,
                                 PrintWriter out) throws IOException {
        while (true) {
            out.println(MENU);
            out.print("请选择：");
            out.flush();
            String choice = in.readLine();
            if (choice == null || choice.strip().equals("0")) return null;
            choice = choice.strip();
            boolean offline = choice.equals("4");
            boolean useDemo = choice.equals("3") || offline;
            if (!useDemo && !choice.equals("1") && !choice.equals("2")) {
                out.println("[系统] 请输入 0 到 4 之间的菜单编号。");
                continue;
            }
            out.print("用户名：");
            out.flush();
            String name = useDemo ? AccountStore.DEMO_NAME : in.readLine();
            if (name == null) return null;
            if (useDemo) out.println(name);
            name = name.strip();
            if (name.isEmpty()) {
                out.println("用户名不能为空。");
                continue;
            }
            out.print("密码：");
            out.flush();
            char[] password;
            if (useDemo) {
                password = AccountStore.DEMO_PASSWORD.toCharArray();
                out.println("********");
            } else if (console == null) {
                String line = in.readLine();
                if (line == null) return null;
                password = line.toCharArray();
            } else {
                password = console.readPassword();
                if (password == null) return null;
            }
            try {
                if (!choice.equals("2")) {
                    if (accounts.matches(name, password)) return new Login(new User(name), offline);
                    out.println("用户名或密码错误。");
                } else if (!validPassword(password)) {
                    out.println("密码至少 8 个字符，并且要同时包含字母和数字。");
                } else if (accounts.register(name, password)) {
                    out.println("注册成功，请选择 1 登录。");
                } else {
                    out.println("用户名已存在。");
                }
            } finally {
                Arrays.fill(password, '\0');
            }
        }
    }

    private static boolean validPassword(char[] password) {
        var text = java.nio.CharBuffer.wrap(password);
        return text.codePoints().count() >= 8 && text.codePoints().anyMatch(Character::isLetter)
                && text.codePoints().anyMatch(Character::isDigit);
    }

    private static Role chooseRole(BufferedReader in, PrintWriter out, MeetingRepository repository, User account) throws IOException {
        Role[] roles = Role.values();
        for (int i = 0; i < roles.length; i++) {
            out.println((i + 1) + ". " + roles[i].id() + " " + roles[i].label());
        }
        while (true) {
            out.println("请输入菜单序号（1–" + roles.length + "）或岗位编号（R01–R07），输入 /history 查看我的历史：");
            String choice = in.readLine();
            if (choice == null) return null;
            choice = choice.strip();
            if (choice.equals("/history")) {
                try { showHistory(repository, account, in, out); }
                catch (IOException e) { out.println("历史文件读取失败，请检查 records 目录。"); }
                continue;
            }
            for (int i = 0; i < roles.length; i++) {
                Role role = roles[i];
                if (String.valueOf(i + 1).equals(choice) || role.id().equalsIgnoreCase(choice)) {
                    out.println(role.id() + " " + role.label() + " · 角色卡");
                    out.println("目标：" + role.goal());
                    out.println("关注点：" + role.focus());
                    out.println("说话风格：" + role.style());
                    out.println("盲区：" + role.blindSpot());
                    out.println("典型表达：“" + role.example() + "”");
                    return role;
                }
            }
            out.println("编号无效，请重新选择。");
        }
    }

    private static void showHistory(MeetingRepository repository, User account, BufferedReader in, PrintWriter out) throws IOException {
        var files = repository.history(account);
        if (files.isEmpty()) { out.println("该账号暂无会议记录。"); return; }
        for (int i = 0; i < files.size(); i++) {
            try (var reader = Files.newBufferedReader(files.get(i))) {
                out.println((i + 1) + ". " + reader.readLine() + " · " + files.get(i).getFileName());
            }
        }
        while (true) {
            out.println("输入记录序号查看，或输入 0 返回：");
            String line = in.readLine();
            if (line == null || line.strip().equals("0")) return;
            for (int i = 0; i < files.size(); i++) {
                if (String.valueOf(i + 1).equals(line.strip())) {
                    out.println(Files.readString(files.get(i)));
                    return;
                }
            }
            out.println("记录编号无效。");
        }
    }

    private static MeetingType chooseMeeting(BufferedReader in, PrintWriter out) throws IOException {
        MeetingType[] types = MeetingType.values();
        for (int i = 0; i < types.length; i++) {
            out.println((i + 1) + ". " + types[i].displayName() + "会 · " + types[i].topic());
        }
        while (true) {
            out.println("请选择会议类型（1–" + types.length + "）：");
            String choice = in.readLine();
            if (choice == null) return null;
            for (int i = 0; i < types.length; i++) {
                if (String.valueOf(i + 1).equals(choice.strip())) return types[i];
            }
            out.println("会议编号无效，请重新选择。");
        }
    }

}
