package com.hkd.exchange.account.api.enums;

import lombok.Getter;

/**
 * 分录类型（复式记账）
 *
 * 复式记账原则：
 * - 借方(DEBIT)：资产增加、负债减少
 * - 贷方(CREDIT)：资产减少、负债增加
 * - 每笔交易借贷必须平衡（借方总额 = 贷方总额）
 *
 * @author HKD Exchange
 */
@Getter
public enum EntryType {

    /** 借方 - 资产增加 */
    DEBIT("DEBIT", "借方"),

    /** 贷方 - 资产减少 */
    CREDIT("CREDIT", "贷方");

    private final String code;
    private final String description;

    EntryType(String code, String description) {
        this.code = code;
        this.description = description;
    }
}
