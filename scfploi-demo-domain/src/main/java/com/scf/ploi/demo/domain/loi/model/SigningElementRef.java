package com.scf.ploi.demo.domain.loi.model;

import lombok.Value;

/**
 * 签约要素引用（另一个上下文的聚合，只存编号）。
 */
@Value
public class SigningElementRef {

    String signingElementNo;
}
