package com.hkd.exchange.account.api.enums;

import lombok.Getter;

/**
 * 账户类型
 *
 * @author HKD Exchange
 */
@Getter
public enum AccountType {

    /** 现货账户 */
    SPOT("SPOT", "现货账户"),

    /** 合约账户 */
    FUTURES("FUTURES", "合约账户"),

    /** 系统账户 */
    SYSTEM("SYSTEM", "系统账户"),

    /** 手续费账户 */
    FEE("FEE", "手续费账户");

    private final String code;
    private final String description;

    AccountType(String code, String description) {
        this.code = code;
        this.description = description;
    }
}
