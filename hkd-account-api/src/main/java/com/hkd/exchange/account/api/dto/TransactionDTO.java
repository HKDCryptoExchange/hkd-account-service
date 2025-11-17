package com.hkd.exchange.account.api.dto;

import com.hkd.exchange.account.api.enums.TransactionStatus;
import com.hkd.exchange.account.api.enums.TransactionType;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 交易DTO
 *
 * @author HKD Exchange
 */
@Data
public class TransactionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 交易ID */
    private Long id;

    /** 业务ID */
    private String businessId;

    /** 用户ID */
    private Long userId;

    /** 交易类型 */
    private TransactionType transactionType;

    /** 币种 */
    private String currency;

    /** 金额 */
    private BigDecimal amount;

    /** 手续费 */
    private BigDecimal fee;

    /** 状态 */
    private TransactionStatus status;

    /** 交易前余额 */
    private BigDecimal balanceBefore;

    /** 交易后余额 */
    private BigDecimal balanceAfter;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 完成时间 */
    private LocalDateTime completedAt;
}
