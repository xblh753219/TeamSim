package campustrade;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

final class Meeting {
    private final MeetingType type;
    private final User account;
    private final Role initialRole;
    private Role userRole;
    private int nextSpeaker;
    private final List<Message> messages = new ArrayList<>();

    Meeting(MeetingType type, User account, Role userRole) {
        this.type = type;
        this.account = account;
        this.initialRole = userRole;
        this.userRole = userRole;
    }

    MeetingType type() { return type; }
    User account() { return account; }
    Role userRole() { return userRole; }
    Role initialRole() { return initialRole; }
    void add(Message message) { messages.add(message); }

    List<Message> recent() {
        var dialogue = messages.stream().filter(m -> !m.source().equals("系统")).toList();
        return dialogue.subList(Math.max(0, dialogue.size() - 6), dialogue.size());
    }

    Message switchTo(Role target) {
        var event = Message.now("系统", target, "SYSTEM", "岗位切换：" + userRole.label() + " → " + target.label());
        userRole = target;
        add(event);
        return event;
    }

    Role speaker(Role mentioned) {
        if (mentioned != null && mentioned != userRole) return mentioned;
        Role[] roles = Role.values();
        Role role;
        do {
            role = roles[nextSpeaker];
            nextSpeaker = (nextSpeaker + 1) % roles.length;
        } while (role == userRole);
        return role;
    }

    String summary() {
        var participants = new LinkedHashSet<String>();
        var points = new LinkedHashSet<String>();
        var decisions = new ArrayList<String>();
        var tasks = new ArrayList<String>();
        var contributors = new LinkedHashSet<Role>();
        participants.add(initialRole.label());
        for (Message m : messages) {
            participants.add(m.role().label());
            if (m.mode().equals("SYSTEM")) continue;
            String text = m.text();
            if (m.source().equals("用户") && (text.startsWith("结论：") || text.startsWith("结论:")) && text.length() > 3) {
                decisions.add(text.substring(3).strip());
            } else if (m.source().equals("用户") && (text.startsWith("待办：") || text.startsWith("待办:")) && text.length() > 3) {
                tasks.add(text.substring(3).strip());
            } else if (contributors.add(m.role())) {
                points.add(m.role().job() + "：" + text);
            }
        }
        return "参与角色：" + String.join("、", participants)
                + "\n讨论要点（各岗位首条意见）：\n  " + (points.isEmpty() ? "无独立讨论发言。" : String.join("\n  ", points))
                + "\n结论：" + (decisions.isEmpty() ? "本场未确认最终方案，议题仍待决。" : String.join("；", decisions))
                + "\n待办：" + (tasks.isEmpty() ? "建议主持人核对本场意见，并确认“" + type.topic() + "”的负责人和期限。" : String.join("；", tasks));
    }
}
