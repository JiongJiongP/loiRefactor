package com.scf.ploi.demo.application.channel;

import lombok.Value;

import java.util.Map;

/**
 * 管道上下文：标准模型 + 扩展点可写的附加数据。
 */
@Value
public class StandardPreApplyContext {

    StandardPreApplyCommand command;
    Map<String, Object> ext;
}
