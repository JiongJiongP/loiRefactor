package com.scf.ploi.demo.application.query.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流水信息项（申请侧审计流水 + 保证金中台调用流水，设计文档 §12）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FlowItemVO {

    private LocalDateTime time;
    private String action;
    private String operatorName;
    private String targetNo;
    private String remark;
}
