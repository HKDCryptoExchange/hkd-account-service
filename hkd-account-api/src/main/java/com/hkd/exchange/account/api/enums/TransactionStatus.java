package com.hkd.exchange.account.api.enums;

import lombok.Getter;

/**
 * 交易状态
 *
 * @author HKD Exchange
 */
@Getter
public enum TransactionStatus {

    /** 待处理 */
    PENDING("PENDING", "待处理"),

    /** 处理中 */
    PROCESSING("PROCESSING", "处理中"),

    /** 成功 */
    SUCCESS("SUCCESS", "成功"),

    /** 失败 */
    FAILED("FAILED", "失败"),

    /** 已取消 */
    CANCELLED("CANCELLED", "已取消");

    private final String code;
    private final String description;

    TransactionStatus(String code, String description) {
        this.code = code;
        this.description = description;
    }
}
