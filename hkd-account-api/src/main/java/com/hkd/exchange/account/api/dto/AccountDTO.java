package com.hkd.exchange.account.api.dto;

import com.hkd.exchange.account.api.enums.AccountType;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 账户DTO
 *
 * @author HKD Exchange
 */
@Data
public class AccountDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 账户ID */
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 账户类型 */
    private AccountType accountType;

    /** 币种 */
    private String currency;

    /** 可用余额 */
    private BigDecimal availableBalance;

    /** 冻结余额 */
    private BigDecimal frozenBalance;

    /** 总余额 */
    private BigDecimal totalBalance;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
