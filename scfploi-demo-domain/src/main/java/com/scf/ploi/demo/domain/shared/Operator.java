package com.scf.ploi.demo.domain.shared;

import lombok.Value;

/**
 * 操作员（动作发起人）。角色校验在 adapter 层 AOP，领域只关心是谁。
 */
@Value
public class Operator {

    String operatorId;
    String operatorName;

    public static Operator system() {
        return new Operator("SYSTEM", "系统");
    }
}
