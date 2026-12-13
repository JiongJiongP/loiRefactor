package com.scf.ploi.demo.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作审计流水（t_operation_log）：用例模板第 6 步与业务同事务追加写入，
 * 支撑详情页"流水信息"页签与操作追溯。只插不更。
 */
@Data
@TableName("t_operation_log")
public class OperationLogPO {

    @TableId(type = IdType.AUTO)
    private Long id;
    /** 操作员编号（系统动作记 SYSTEM） */
    private String operatorId;
    private String operatorName;
    /** 动作名（如 ACCEPT / START_APPROVAL / ROLLBACK_TO_ACCEPT） */
    private String action;
    /** 动作对象编号（申请号/预申请号） */
    private String targetNo;
    private String remark;
    private LocalDateTime createTime;
}
