package com.hkd.exchange.account.exception;

import lombok.Getter;

/**
 * 业务异常
 *
 * @author HKD Exchange
 */
@Getter
public class BusinessException extends RuntimeException {

    private final Integer code;

    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    public BusinessException(String message) {
        super(message);
        this.code = 500;
    }

    /**
     * 余额不足异常
     */
    public static BusinessException insufficientBalance(String currency, String required, String available) {
        return new BusinessException(40001,
                String.format("余额不足: 币种=%s, 需要=%s, 可用=%s", currency, required, available));
    }

    /**
     * 账户不存在异常
     */
    public static BusinessException accountNotFound(Long userId, String currency) {
        return new BusinessException(40002,
                String.format("账户不存在: userId=%d, currency=%s", userId, currency));
    }

    /**
     * 交易不存在异常
     */
    public static BusinessException transactionNotFound(String businessId) {
        return new BusinessException(40003,
                String.format("交易不存在: businessId=%s", businessId));
    }

    /**
     * 借贷不平衡异常
     */
    public static BusinessException journalNotBalanced(String debit, String credit) {
        return new BusinessException(40004,
                String.format("借贷不平衡: 借方=%s, 贷方=%s", debit, credit));
    }

    /**
     * 分布式锁获取失败
     */
    public static BusinessException lockAcquisitionFailed(String lockKey) {
        return new BusinessException(40005,
                String.format("获取分布式锁失败: %s", lockKey));
    }
}
