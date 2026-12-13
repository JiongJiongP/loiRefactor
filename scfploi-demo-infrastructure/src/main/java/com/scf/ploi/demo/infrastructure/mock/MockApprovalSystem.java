package com.scf.ploi.demo.infrastructure.mock;

import com.scf.ploi.demo.api.dto.ApprovalCallbackRequestDTO.ApprovalResult;
import com.scf.ploi.demo.application.approval.ApprovalAutoResultEvent;
import com.scf.ploi.demo.domain.loi.model.ApprovalFlowInfo;
import com.scf.ploi.demo.domain.loi.port.ApprovalSystemPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 审批流系统（行内自有）mock：
 * - startFlow 创建四岗流程；按 demo.approval.delay-ms 延迟后按 demo.approval.auto-return 推演
 *   （pass / toInitiator / toCustomer）并发布 ApprovalAutoResultEvent；
 * - delay-ms<=0 时同步完成（测试与演示确定性）；
 * - queryFlow 返回四岗节点进度与审核意见（详情页审批流节点图/审核意见页签）。
 */
@Component
public class MockApprovalSystem implements ApprovalSystemPort {

    private static final List<String> FOUR_POSTS = Arrays.asList("客户经理复核", "产品审核", "风险审核", "放款审核");

    private final ApplicationEventPublisher publisher;
    private final Map<String, ApprovalFlowInfo> flows = new ConcurrentHashMap<>();

    @Value("${demo.approval.delay-ms:3000}")
    private long delayMs;

    @Value("${demo.approval.auto-return:pass}")
    private String autoReturn;

    public MockApprovalSystem(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public String startFlow(String applyNo, int round) {
        String flowId = "APR-" + applyNo + "-" + round;
        List<ApprovalFlowInfo.ApprovalNode> nodes = new ArrayList<>();
        for (String post : FOUR_POSTS) {
            nodes.add(new ApprovalFlowInfo.ApprovalNode(post,
                    ApprovalFlowInfo.ApprovalNode.NodeStatus.PENDING, null, null));
        }
        flows.put(applyNo, new ApprovalFlowInfo(flowId, nodes));

        if (delayMs <= 0) {
            complete(applyNo, flowId, round);
        } else {
            // 延迟完成携带创建时的 flowId/round：定时器触发时若申请已进入新一轮
            // （flows 中已是新 flowId），旧轮定时器必须跳过，不得完成新轮流程
            new Thread(() -> {
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                complete(applyNo, flowId, round);
            }).start();
        }
        return flowId;
    }

    @Override
    public ApprovalFlowInfo queryFlow(String applyNo, String flowId) {
        return flows.get(applyNo);
    }

    /**
     * 推演审批结果（延迟后/同步调用）：按 demo.approval.auto-return 配置
     * 标记通过的岗数（退回场景 0 岗通过），并发布 ApprovalAutoResultEvent 走正式回执用例。
     * 只在当前流程仍是创建时的那轮（flowId 一致）时生效。
     */
    private void complete(String applyNo, String flowId, int round) {
        ApprovalFlowInfo flow = flows.get(applyNo);
        if (flow == null || !flow.getFlowId().equals(flowId)) {
            return; // 旧轮定时器到期，当前已是新一轮流程——跳过，不误发旧轮回执
        }
        List<ApprovalFlowInfo.ApprovalNode> nodes = new ArrayList<>(flow.getNodes());
        ApprovalResult result;
        String remark = null;
        switch (autoReturn) {
            case "toInitiator":
                markPassed(nodes, 0, "同意");
                result = ApprovalResult.RETURN_INITIATOR;
                remark = "补充担保材料（mock 退回发起人）";
                break;
            case "toCustomer":
                markPassed(nodes, 0, "同意");
                result = ApprovalResult.RETURN_CUSTOMER;
                remark = "客户提交信息有误（mock 退回网银）";
                break;
            default:
                markPassed(nodes, FOUR_POSTS.size(), "同意");
                result = ApprovalResult.PASSED;
        }
        flows.put(applyNo, new ApprovalFlowInfo(flow.getFlowId(), nodes));
        publisher.publishEvent(new ApprovalAutoResultEvent(applyNo, flow.getFlowId(), round, result, remark));
    }

    /** 把前 count 个岗标记为通过（四岗只建模进度展示，不影响三态结果推演）。 */
    private void markPassed(List<ApprovalFlowInfo.ApprovalNode> nodes, int count, String opinion) {
        for (int i = 0; i < count && i < nodes.size(); i++) {
            ApprovalFlowInfo.ApprovalNode old = nodes.get(i);
            nodes.set(i, new ApprovalFlowInfo.ApprovalNode(old.getPostName(),
                    ApprovalFlowInfo.ApprovalNode.NodeStatus.PASSED, opinion, "mock岗"));
        }
    }

    // 演示/测试钩子
    public void setDelayMs(long delayMs) {
        this.delayMs = delayMs;
    }

    public void setAutoReturn(String autoReturn) {
        this.autoReturn = autoReturn;
    }
}
