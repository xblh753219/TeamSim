package campustrade;

enum MeetingType {
    REQUIREMENTS("需求评审", "首发是否加入即时聊天？",
            "既定首发范围包含向卖家留言。客户提出增加即时聊天，请评估变更的收益和工期。"),
    DESIGN("设计评审", "举报后是否先隐藏商品？",
            "学生举报了一件仍在展示的商品。请比较先隐藏再审核与审核通过后再隐藏的影响。"),
    RETROSPECTIVE("迭代复盘", "留言联调为什么延期？",
            "模拟情境：前后端对发送成功的定义不一致，直到联调才发现，测试推迟了两天。请讨论下轮怎样提前发现分歧。");

    private final String name;
    private final String topic;
    private final String context;

    String context() { return context; }
    String topic() { return topic; }
    String displayName() { return name; }

    MeetingType(String name, String topic, String context) {
        this.name = name;
        this.topic = topic;
        this.context = context;
    }

    String title() {
        return "CampusTrade v1.0 " + name + "会：" + topic;
    }
}
