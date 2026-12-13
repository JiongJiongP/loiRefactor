package com.scf.ploi.demo.application.preapply;

import lombok.Value;

/**
 * L601 管道返回：预申请号 + 处理后的状态。
 */
@Value
public class PreApplyResultDTO {

    /** 银行预申请号，退回重推沿用原编号。 */
    String preApplyNo;
    /** 保存后的预申请状态。 */
    String status;
}
