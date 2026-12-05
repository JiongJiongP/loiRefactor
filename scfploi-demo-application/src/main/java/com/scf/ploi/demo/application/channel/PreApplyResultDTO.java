package com.scf.ploi.demo.application.channel;

import lombok.Value;

/**
 * L601 管道返回：预申请号 + 处理后的状态。
 */
@Value
public class PreApplyResultDTO {

    String preApplyNo;
    String status;
}
