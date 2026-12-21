package campustrade;

class MockLlmClient implements LlmClient {
    public String respond(Meeting meeting, Role speaker, String input) {
        return reply(meeting.type(), speaker, input);
    }

    String reply(MeetingType meeting, Role speaker, String input) {
        return switch (meeting) {
            case REQUIREMENTS -> requirementsReply(speaker, input);
            case DESIGN -> designReply(speaker, input);
            case RETROSPECTIVE -> retrospectiveReply(speaker, input);
        };
    }

    private String designReply(Role speaker, String input) {
        boolean falseReport = input.contains("误报") || input.contains("误判") || input.contains("申诉");
        return switch (speaker) {
            case CUSTOMER -> falseReport ? "被误报的卖家可能正在约取货。我希望有人能告诉他，最晚多久恢复展示。"
                    : "我倾向先隐藏。万一是虚假商品，等审核的这段时间还有学生会联系卖家。";
            case PRODUCT -> falseReport ? "建议记录误隐藏率和恢复用时，再决定哪些举报理由值得立即隐藏。"
                    : "普通纠纷先审核，涉及人身风险的举报优先处理。两类分别定时限怎么样？";
            case MANAGER -> falseReport ? "谁来处理申诉？先算每天的单量和审核人时，否则恢复时限很难兑现。"
                    : "全面先隐藏需要有人及时复核。请给我值班安排，再定首发能承诺的处理时间。";
            case ARCHITECT -> falseReport ? "恢复展示要保留原审核轨迹。搜索结果和详情页怎样同步恢复？"
                    : "举报是审核事件，商品可见性是状态。建议分开记录，否则并发举报可能互相覆盖。";
            case BACKEND -> falseReport ? "申诉通过时先检查有无其他有效举报，再更新商品状态，避免错误恢复。"
                    : "请定一下重复举报的规则。我建议按举报人和商品去重，审核接口返回当前可见状态。";
            case FRONTEND -> falseReport ? "卖家需要从下架提示进入申诉，提交后还能查看进度。恢复展示时怎样通知他？"
                    : "商品隐藏后，买家从收藏页点进去应该看到什么？建议明确提示正在审核。";
            case TESTER -> falseReport ? "我会验证误报撤销后，列表、收藏和详情页都恢复展示，原举报记录仍可查。"
                    : "我建议分别测单次举报、重复举报和审核驳回。请先明确三种情况的预期可见状态。";
        };
    }

    private String retrospectiveReply(Role speaker, String input) {
        boolean verify = input.contains("验收") || input.contains("验证") || input.contains("回归");
        return switch (speaker) {
            case CUSTOMER -> verify ? "验收时我用两个学生账号发一条取货留言。卖家能看到，才算这条链路走通。"
                    : "上轮直到演示才看到买家和卖家的页面。下轮我想在联调前先核对一遍取货流程。";
            case PRODUCT -> verify ? "下次评审先让三方分别解释发送成功。如果答案仍不同，验收标准还要改。"
                    : "我会把留言需求里的“成功”写成买家能观察到的结果，请前后端一起确认。";
            case MANAGER -> verify ? "下轮记录接口确认日和首次联调日，复盘时再比较因定义分歧造成的延期天数。"
                    : "我倾向先交换接口样例，只有分歧没解决才开评审会。每次都加会会挤占联调时间。";
            case ARCHITECT -> verify ? "请让客户端和服务端根据同一张状态表分别走一遍超时场景，核对状态是否一致。"
                    : "我建议明确区分服务端已保存和对方已查看，让接口和界面共用这两种状态的定义。";
            case BACKEND -> verify ? "我会用接口样例跑契约测试，检查写入成功和写入失败是否返回约定的结果。"
                    : "上轮接口返回的成功和页面文案有歧义。下轮我先给前端一对成功和失败的响应样例。";
            case FRONTEND -> verify ? "我会把成功和超时两个样例接到页面，让测试同学在联调前确认提示语。"
                    : "只看接口字段还不够，我希望评审时同时展示买家页面，让团队当场核对文案。";
            case TESTER -> verify ? "我会在联调前执行双方确认的用例，记录剩余分歧数，再跟这次推迟两天的情况对照。"
                    : "测试介入时分歧已经造成返工。我建议带着超时和重试用例参加下一次接口评审。";
        };
    }

    private String requirementsReply(Role speaker, String input) {
        boolean limitedTime = input.contains("工期") || input.contains("延期") || input.contains("排期");
        boolean offline = input.contains("离线") || input.contains("断网");
        return switch (speaker) {
            case PRODUCT -> {
                if (offline) yield "买家下课后能找到卖家的答复，就能继续约取货。我们能把这点写进首发验收吗？";
                if (limitedTime) yield "如果只够做一种沟通方式，先统计有多少交易因为联系不及时而取消，再定范围。";
                yield "先明确首发要帮哪类用户解决什么问题。买卖双方约好取货，用留言够不够？";
            }
            case ARCHITECT -> {
                if (offline) yield "要支持重连补收，先约定消息保留多久，再比较客户端拉取和服务端推送。";
                if (limitedTime) yield "首发若沿用现有请求接口，改动会小一些。能先给出允许的消息延迟吗？";
                yield "即时聊天需要维持连接。先估高峰在线人数，再判断是否值得为首发引入长连接。";
            }
            case BACKEND -> {
                if (offline) yield "重连后客户端可能再发一次。建议两次请求带同一个消息编号，服务端只入库一次。";
                if (limitedTime) yield "请先定发送和查询接口的字段，我按接口估开发时间，和前端约联调日期。";
                yield "先约定发送接口什么时候返回成功。我建议消息写入后返回编号，客户端凭编号查询。";
            }
            case FRONTEND -> {
                if (offline) yield "断网时先显示发送失败，保留原文和重试按钮。重连后用户还需要再按一次吗？";
                if (limitedTime) yield "如果先上留言，界面得说清什么时候能看到回复，否则买家会一直等在页面上。";
                yield "买家点完发送就锁屏了，回来时怎样看出卖家有没有收到？我需要先定界面上的状态。";
            }
            case CUSTOMER -> {
                if (offline) yield "买家下课后才上线也很常见。我希望他能看到卖家之前发来的取货地点。";
                if (limitedTime) yield "如果要推迟即时聊天，请先演示买家怎么收到卖家的留言，再决定首发范围。";
                yield "买家在校门口等取货时需要马上联系卖家。我希望首发支持即时聊天。";
            }
            case MANAGER -> {
                if (offline) yield "离线补发会增加联调时间。建议首发保证留言可查，把实时送达单独估时。";
                if (limitedTime) yield "先分别估算留言和即时聊天的开发、联调人日，再决定即时聊天能否进首发。";
                yield "我主张首发先做留言。即时聊天还涉及重连和消息送达，需要团队先给出排期。";
            }
            case TESTER -> {
                if (offline) yield "断网后再连接，刚发的消息应该出现几次？请先确定预期，我据此设计回归用例。";
                if (limitedTime) yield "排期里要留出双端联调时间。建议把断网重试和重复消息列为上线前必测项。";
                yield "请先明确怎样算送达。我会用两个账号验证买家发送、卖家接收和消息顺序。";
            }
        };
    }
}
