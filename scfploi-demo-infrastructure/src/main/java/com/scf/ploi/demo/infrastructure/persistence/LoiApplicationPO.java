package com.scf.ploi.demo.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 开立申请持久化对象（t_loi_application）：聚合值对象平铺为列。
 * 字段含义与聚合一一对应，见 {@link com.scf.ploi.demo.domain.loi.model.LoiApplicationDO}。
 */
@Data
@TableName("t_loi_application")
public class LoiApplicationPO {

    /** 自增代理键（业务键是 apply_no，有唯一索引） */
    @TableId(type = IdType.AUTO)
    private Long id;
    private String applyNo;
    private String status;
    private String customerNo;
    private String customerName;
    private BigDecimal amount;
    private String currency;
    private LocalDate startDate;
    private LocalDate endDate;
    private String guaranteeType;
    private String channel;
    private String signingElementNo;
    private String marginAccountNo;
    private String preApplyNo;
    /** 作业系统生成成功后回填的主合同号 */
    private String masterContractNo;
    /** 审批轮次（退回发起人/审核回滚后重发时 +1，outbox 下游幂等键组成部分） */
    private Integer approvalRound;
    /** 当前轮审批流实例号（回执后回填；退回/回滚时清空） */
    private String approvalFlowId;
    /** 当前轮作业请求号（发送/重发时由聚合生成，outbox 下游幂等键） */
    private String jobRequestId;
    /** 本轮作业是否已提交作业系统（事件处理器投递成功后置 true） */
    private Boolean jobSubmitted;
    /** 退回/回滚备注 */
    private String remark;
    /** 补充信贷信息三要素（详情页手工录入） */
    private String creditUse;
    private String repaymentSource;
    private String creditRemark;
    /** 补充信贷信息是否已确认（发起审批的前置 guard） */
    private Boolean creditConfirmed;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
