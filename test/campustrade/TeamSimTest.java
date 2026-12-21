package campustrade;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;

public class TeamSimTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private final User demo = new User("demo");

    @Test public void accountSurvivesRestartAndRejectsDuplicate() throws Exception {
        Path data = temp.newFolder().toPath();
        var store = new AccountStore(data);
        assertTrue(store.matches("demo", "Java@2026".toCharArray()));
        assertTrue(store.register("同学", "testing123".toCharArray()));
        assertFalse(store.register("同学", "second123".toCharArray()));
        assertTrue(new AccountStore(data).matches("同学","testing123".toCharArray()));
        assertFalse(store.matches("同学","wrong".toCharArray()));
        assertFalse(Files.readString(data.resolve("users.properties")).contains("testing123"));
    }

    @Test public void roleRotationExcludesCurrentUserAfterSwitch() {
        var m = new Meeting(MeetingType.DESIGN, demo, Role.TESTER);
        var seen = new java.util.HashSet<Role>();
        for (int i = 0; i < 6; i++) seen.add(m.speaker(null));
        assertEquals(6, seen.size());
        assertFalse(seen.contains(Role.TESTER));
        assertEquals(Role.BACKEND, m.speaker(Role.BACKEND));
        assertTrue(m.switchTo(Role.BACKEND).line().contains("岗位切换"));
        for (int i = 0; i < 8; i++) assertNotEquals(Role.BACKEND, m.speaker(null));
    }

    @Test public void recentKeepsSixDialogueMessagesInOrder() {
        var m = new Meeting(MeetingType.REQUIREMENTS,demo,Role.TESTER);
        for (int i = 0; i < 9; i++) m.add(Message.now("用户",Role.TESTER,"TEXT","提问"+i));
        m.switchTo(Role.FRONTEND);
        assertEquals(6,m.recent().size());
        assertEquals("提问3",m.recent().get(0).text());
        assertTrue(m.recent().get(5).line().endsWith("TEXT | 提问8"));
    }

    @Test public void historyIsScopedToAccountAndReadsOldFormat() throws Exception {
        Path dir = temp.newFolder().toPath();
        var repo = new MeetingRepository(dir);
        var m = new Meeting(MeetingType.DESIGN,demo,Role.TESTER);
        Path f = repo.start(m);
        repo.append(f,"结论：人工复核");
        Files.writeString(dir.resolve("旧会议.txt"),m.type().title()+"\n"+m.type().context()+"\n参会账号：demo\n");
        assertEquals(2,new MeetingRepository(dir).history(demo).size());
        assertTrue(repo.history(new User("other")).isEmpty());
        assertTrue(Files.readString(f).contains("人工复核"));
    }

    @Test public void summarySeparatesDecisionsFromSuggestions() {
        var m = new Meeting(MeetingType.RETROSPECTIVE,demo,Role.MANAGER);
        m.add(Message.now("Mock",Role.CUSTOMER,"TEXT","我希望先做聊天"));
        assertTrue(m.summary().contains("本场未确认最终方案"));
        m.add(Message.now("用户",Role.MANAGER,"VOICE","结论：先统一接口"));
        m.add(Message.now("用户",Role.MANAGER,"TEXT","待办：赵磊周五给出样例"));
        assertTrue(m.summary().contains("结论：先统一接口"));
        assertTrue(m.summary().contains("待办：赵磊周五给出样例"));
    }

    @Test public void httpBuildsPromptAndParsesReply() throws Exception {
        var body = new AtomicReference<String>();
        var hits = new AtomicInteger();
        var server = fixture(200,"{\"choices\":[{\"message\":{\"content\":\"先确认接口。\"}}]}",body,hits);
        try {
            var meeting = new Meeting(MeetingType.DESIGN,demo,Role.TESTER);
            for (int i=0;i<7;i++) meeting.add(Message.now("用户",Role.TESTER,"TEXT","发言"+i));
            assertEquals("先确认接口。",client(server).respond(meeting,Role.BACKEND,"当前提问"));
            var turns = JsonParser.parseString(body.get()).getAsJsonObject().getAsJsonArray("messages");
            assertEquals(8,turns.size());
            assertFalse(body.get().contains("发言0"));
            for (String s : new String[]{"发言1","发言6","当前提问","赵磊","孙悦","设计评审","CampusTrade"}) assertTrue(body.get().contains(s));
        } finally { server.stop(0); }
    }

    @Test public void httpRecoversFromAuthenticationRateLimitAndMalformedJson() throws Exception {
        for (int status : new int[]{401,429,200}) {
            var hits=new AtomicInteger();
            var server=fixture(status,"invalid",new AtomicReference<>(),hits);
            try {
                String output=runMeeting("试一下\n/end\n",client(server),new TestVoice(false));
                assertTrue(output.contains("本场已转入离线 Mock"));
                assertTrue(output.contains("已保存 1 轮"));
                assertEquals(status==429 ? 2 : 1,hits.get());
            } finally { server.stop(0); }
        }
    }

    @Test public void mixedVoiceTurnAndCancelledSwitch() throws Exception {
        String output = runMeeting("/switch R02\nn\n文字提问\n/voice\n/end\n",new MockLlmClient(),new TestVoice(true));
        assertTrue(output.contains("已取消切换"));
        assertTrue(output.contains("已保存 2 轮"));
        assertTrue(output.contains("识别文字：现场输入测试替身"));
        String log = Files.readString(lastFile);
        assertTrue(log.contains("VOICE | 现场输入测试替身"));
        assertFalse(log.contains("岗位切换："));
    }

    @Test public void failedRecognitionLeavesKeyboardAvailable() throws Exception {
        String output = runMeeting("/voice\n我改用文字\n/end\n",new MockLlmClient(), new TestVoice(false));
        assertTrue(output.contains("可继续打字"));
        assertTrue(output.contains("已保存 1 轮"));
        assertTrue(Files.readString(lastFile).contains("TEXT | 我改用文字"));
    }

    @Test public void unavailableEndpointAndTimeoutRecoverOffline() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/", exchange -> {
            try (exchange) {
                try { Thread.sleep(350); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        });
        server.start();
        var slow = new HttpLlmClient(URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/"),
                "test","test",Duration.ofMillis(70));
        try {
            assertTrue(runMeeting("测试超时\n/end\n",slow,new TestVoice(false)).contains("超时"));
        } finally { server.stop(0); }
        assertTrue(runMeeting("测试断网\n/end\n",slow,new TestVoice(false)).contains("本场已转入离线 Mock"));
    }

    @Test public void failedPlaybackPreservesVisibleReply() throws Exception {
        VoiceService brokenSpeaker = new VoiceService() {
            public String listen() { return "模拟识别输入"; }
            public void speak(String text) throws VoiceException { throw new VoiceException("播放失败"); }
        };
        String output=runMeeting("/voice\n继续\n/end\n",new MockLlmClient(),brokenSpeaker);
        assertTrue(output.contains("回复已显示，可继续打字"));
        assertTrue(output.contains("已保存 2 轮"));
        assertTrue(Files.readString(lastFile).contains("VOICE | 模拟识别输入"));
    }

    @Test public void blockedArchivePathPrintsUnsavedTranscript() throws Exception {
        var text = new StringWriter();
        new MeetingConsole(new BufferedReader(new StringReader("一条意见\n/end\n")),new PrintWriter(text,true),
                new MeetingRepository(temp.newFile().toPath()),new TestVoice(false),new MockLlmClient(),
                new Meeting(MeetingType.DESIGN,demo,Role.TESTER)).run();
        assertTrue(text.toString().contains("未能存盘"));
        assertTrue(text.toString().contains("TEXT | 一条意见"));
        assertFalse(text.toString().contains("已保存 1 轮"));
    }

    @Test public void twoMentionsCountAsOneRoundAndPreviewDoesNotSaveTwice() throws Exception {
        String output = runMeeting("@R07 @R02 是否先隐藏？\n待办：周五复核\n/summary\n/end\n",
                new MockLlmClient(), new TestVoice(false));
        String log = Files.readString(lastFile);
        assertTrue(output.contains("已完成 2 轮"));
        assertTrue(output.contains("已保存 2 轮会议"));
        assertTrue(output.indexOf("待办：周五复核") != output.lastIndexOf("待办：周五复核"));
        assertEquals(1, log.lines().filter(s -> s.startsWith("参与角色：")).count());
        var turns = log.lines().filter(s -> s.contains(" | TEXT | ")).toList();
        assertEquals(5, turns.size());
        assertTrue(turns.get(1).contains("何总"));
        assertTrue(turns.get(2).contains("陈诚"));
    }

    @Test public void validatesAllMentionsBeforeSendingAndDeduplicates() throws Exception {
        String output = runMeeting("/switch R02\ny\n@R07 @R02 自己\n@R03 @R04 @R05 超额\n"
                + "@R07 @R99 无效\n@R01 @r01 重复点名\n/end\n", new MockLlmClient(), new TestVoice(false));
        assertTrue(output.contains("已保存 1 轮会议"));
        String log = Files.readString(lastFile);
        assertEquals(1, log.lines().filter(s -> s.contains(" | Mock | ")).count());
        assertTrue(log.contains(" | Mock | 张岚"));
    }

    private Path lastFile;
    private String runMeeting(String input,LlmClient llm, VoiceService voice) throws Exception {
        Path dir=temp.newFolder().toPath();
        var repo=new MeetingRepository(dir);
        var text=new StringWriter();
        new MeetingConsole(new BufferedReader(new StringReader(input)),new PrintWriter(text,true),repo,voice,llm,
                new Meeting(MeetingType.DESIGN,demo,Role.TESTER)).run();
        lastFile=repo.history(demo).get(0);
        return text.toString();
    }

    private static class TestVoice implements VoiceService {
        private final boolean available;
        TestVoice(boolean available) { this.available=available; }
        public String listen() throws VoiceException {
            if (!available) throw new VoiceException("测试设备不可用。");
            return "现场输入测试替身";
        }
        public void speak(String text) { assertFalse(text.isEmpty()); }
    }

    private static HttpServer fixture(int status,String response,AtomicReference<String> body,AtomicInteger hits) throws IOException {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/", exchange -> {
            try (exchange) {
                hits.incrementAndGet();
                body.set(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
                byte[] bytes=response.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status,bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.start();
        return server;
    }

    private static HttpLlmClient client(HttpServer server) {
        return new HttpLlmClient(URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/"),
                "local-test","test",Duration.ofSeconds(3));
    }
}
