package com.scf.ploi.demo.application.query.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 可用动作（状态机驱动前端渲染，设计文档 §7.4）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActionVO {

    private String action;
    private String httpPath;
    private String role;
}
