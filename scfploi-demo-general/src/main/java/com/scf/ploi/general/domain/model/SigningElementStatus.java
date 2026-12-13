package com.scf.ploi.general.domain.model;

/**
 * 签约要素状态。DEMO 只建模 ACTIVE 一值；生产引入停用等状态时，
 * 仓储回灌需补 rehydrate 工厂（当前复用 create 会丢失库存状态值，见 SigningElementRepositoryImpl 注释）。
 */
public enum SigningElementStatus {

    ACTIVE
}
