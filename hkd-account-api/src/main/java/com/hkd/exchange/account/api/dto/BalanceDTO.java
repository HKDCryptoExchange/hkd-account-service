package com.hkd.exchange.account.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 余额DTO
 *
 * @author HKD Exchange
 */
@Data
public class BalanceDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 币种 */
    private String currency;

    /** 可用余额 */
    private BigDecimal availableBalance;

    /** 冻结余额 */
    private BigDecimal frozenBalance;

    /** 总余额 */
    private BigDecimal totalBalance;

    /** 估值（USD） */
    private BigDecimal estimatedValue;

    public BalanceDTO() {
    }

    public BalanceDTO(String currency, BigDecimal availableBalance, BigDecimal frozenBalance, BigDecimal totalBalance) {
        this.currency = currency;
        this.availableBalance = availableBalance;
        this.frozenBalance = frozenBalance;
        this.totalBalance = totalBalance;
    }
}
