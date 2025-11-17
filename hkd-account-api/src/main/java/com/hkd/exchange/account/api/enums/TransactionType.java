package com.hkd.exchange.account.api.enums;

import lombok.Getter;

/**
 * 交易类型
 *
 * @author HKD Exchange
 */
@Getter
public enum TransactionType {

    /** 充值 */
    DEPOSIT("DEPOSIT", "充值"),

    /** 提现 */
    WITHDRAW("WITHDRAW", "提现"),

    /** 交易买入 */
    TRADE_BUY("TRADE_BUY", "交易买入"),

    /** 交易卖出 */
    TRADE_SELL("TRADE_SELL", "交易卖出"),

    /** 手续费 */
    FEE("FEE", "手续费"),

    /** 资金冻结 */
    FREEZE("FREEZE", "资金冻结"),

    /** 资金解冻 */
    UNFREEZE("UNFREEZE", "资金解冻"),

    /** 冷热钱包转账 */
    WALLET_TRANSFER("WALLET_TRANSFER", "钱包转账"),

    /** 系统调账 */
    ADJUSTMENT("ADJUSTMENT", "系统调账");

    private final String code;
    private final String description;

    TransactionType(String code, String description) {
        this.code = code;
        this.description = description;
    }
}
