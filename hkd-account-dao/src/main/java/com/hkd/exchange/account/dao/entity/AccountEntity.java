package com.hkd.exchange.account.dao.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.hkd.exchange.account.api.enums.AccountType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 账户实体 - 复式记账账户模型
 *
 * 设计要点：
 * 1. 使用DECIMAL类型存储金额，避免浮点数精度问题
 * 2. available_balance（可用余额）+ frozen_balance（冻结余额）= total_balance（总余额）
 * 3. 所有余额操作必须使用分布式锁，确保并发安全
 * 4. 支持乐观锁版本控制，防止并发更新
 * 5. 分库分表：按user_id % 4分4个库
 *
 * @author HKD Exchange
 */
@Data
@TableName("accounts")
public class AccountEntity {

    /**
     * 主键ID（雪花算法生成）
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 用户ID（分库分表字段）
     */
    private Long userId;

    /**
     * 账户类型（现货/合约/系统）
     */
    private AccountType accountType;

    /**
     * 币种代码（USD、BTC、ETH、USDT等）
     */
    private String currency;

    /**
     * 可用余额（DECIMAL(36,18)高精度）
     */
    private BigDecimal availableBalance;

    /**
     * 冻结余额（订单冻结、提现冻结等）
     */
    private BigDecimal frozenBalance;

    /**
     * 总余额（available + frozen，用于快速查询）
     */
    private BigDecimal totalBalance;

    /**
     * 乐观锁版本号
     */
    @Version
    private Long version;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    /**
     * 逻辑删除标志
     */
    @TableLogic
    private Boolean deleted;

    /**
     * 计算总余额
     */
    public void calculateTotalBalance() {
        this.totalBalance = this.availableBalance.add(this.frozenBalance);
    }

    /**
     * 增加可用余额
     */
    public void addAvailableBalance(BigDecimal amount) {
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        this.availableBalance = this.availableBalance.add(amount);
        calculateTotalBalance();
    }

    /**
     * 减少可用余额
     */
    public void subtractAvailableBalance(BigDecimal amount) {
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        if (this.availableBalance.compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient available balance");
        }
        this.availableBalance = this.availableBalance.subtract(amount);
        calculateTotalBalance();
    }

    /**
     * 冻结资金（可用余额转为冻结余额）
     */
    public void freeze(BigDecimal amount) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Freeze amount must be positive");
        }
        if (this.availableBalance.compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient available balance to freeze");
        }
        this.availableBalance = this.availableBalance.subtract(amount);
        this.frozenBalance = this.frozenBalance.add(amount);
        calculateTotalBalance();
    }

    /**
     * 解冻资金（冻结余额转为可用余额）
     */
    public void unfreeze(BigDecimal amount) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Unfreeze amount must be positive");
        }
        if (this.frozenBalance.compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient frozen balance to unfreeze");
        }
        this.frozenBalance = this.frozenBalance.subtract(amount);
        this.availableBalance = this.availableBalance.add(amount);
        calculateTotalBalance();
    }

    /**
     * 扣减冻结余额（提现成功时使用）
     */
    public void deductFrozenBalance(BigDecimal amount) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Deduct amount must be positive");
        }
        if (this.frozenBalance.compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient frozen balance to deduct");
        }
        this.frozenBalance = this.frozenBalance.subtract(amount);
        calculateTotalBalance();
    }
}
