package campustrade;

enum Role {
    TESTER("R06", "孙悦", "测试工程师", "让每个上线条件都能用测试验证",
            "边界、回归、质量门禁", "先问预期结果，再逐项核对", "容易低估业务优先级",
            "卖家离线时，买家应该看到什么状态？"),
    CUSTOMER("R07", "何总", "客户代表", "让师生能顺利约好时间和地点完成交易",
            "业务价值、预算、验收、口碑", "直接讲买卖双方遇到的实际困难", "容易低估技术约束，承诺过多",
            "买家已经到校门口了，卖家怎么知道？"),
    MANAGER("R02", "陈诚", "项目经理", "让首发范围、负责人和交付日期都可落实",
            "计划、风险、依赖、行动项", "用人日和截止日期追问进度", "容易低估跨端联调成本",
            "加上重连要多几个人日，谁来估？"),
    PRODUCT("R01", "张岚", "产品负责人", "把首发范围收敛到影响成交的核心需求",
            "用户价值、范围、验收标准", "先问为谁解决什么问题，再定优先级", "赶进度时容易压缩测试时间",
            "首发要解决的是约好取货，还是随时聊天？"),
    ARCHITECT("R03", "王工", "架构师", "在容量与安全约束下选出可维护的方案",
            "结构、性能、安全、技术债", "先列约束，再比较方案", "容易忽视排期和用户等待的感受",
            "高峰期预计有多少连接？这个数会影响方案。"),
    BACKEND("R04", "赵磊", "后端开发", "让消息接口和数据在重试时也保持一致",
            "API、数据模型、并发、稳定性", "先定接口契约，再谈实现", "容易忽略买卖双方看到的交互细节",
            "先定消息编号，同一条重发不能写成两条。"),
    FRONTEND("R05", "周敏", "前端开发", "让用户看懂每条消息的状态和下一步操作",
            "交互、兼容性、接口联调", "从用户操作出发，用反例追问", "容易低估服务端容量和开发成本",
            "点了发送又切到后台，回来时这一行显示什么？");

    private final String id;
    private final String name;
    private final String job;
    private final String goal;
    private final String focus;
    private final String style;
    private final String blindSpot;
    private final String example;

    String id() { return id; }
    String job() { return job; }
    String focus() { return focus; }
    String example() { return example; }
    String blindSpot() { return blindSpot; }
    String style() { return style; }
    String goal() { return goal; }

    Role(String id, String name, String job, String goal, String focus,
         String style, String blindSpot, String example) {
        this.id = id;
        this.name = name;
        this.job = job;
        this.goal = goal;
        this.focus = focus;
        this.style = style;
        this.blindSpot = blindSpot;
        this.example = example;
    }

    static Role byId(String id) {
        for (Role role : values()) if (role.id.equalsIgnoreCase(id)) return role;
        return null;
    }

    String label() {
        return name + "（" + job + "）";
    }
}
