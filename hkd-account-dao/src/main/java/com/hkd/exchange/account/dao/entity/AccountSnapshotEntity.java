package com.hkd.exchange.account.dao.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.hkd.exchange.account.api.enums.AccountType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 账户快照实体 - 用于对账和审计
 *
 * 设计要点：
 * 1. 每日凌晨2点定时任务生成快照
 * 2. 用于链上资产对账（快照余额 vs 链上余额）
 * 3. 用于资金流水审计和异常检测
 * 4. TimescaleDB存储，支持时序查询
 *
 * @author HKD Exchange
 */
@Data
@TableName("account_snapshots")
public class AccountSnapshotEntity {

    /**
     * 主键ID（雪花算法）
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 快照日期（用于查询和分区）
     */
    private LocalDate snapshotDate;

    /**
     * 账户ID
     */
    private Long accountId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 账户类型
     */
    private AccountType accountType;

    /**
     * 币种
     */
    private String currency;

    /**
     * 快照时可用余额
     */
    private BigDecimal availableBalance;

    /**
     * 快照时冻结余额
     */
    private BigDecimal frozenBalance;

    /**
     * 快照时总余额
     */
    private BigDecimal totalBalance;

    /**
     * 当日充值总额
     */
    private BigDecimal dailyDeposit;

    /**
     * 当日提现总额
     */
    private BigDecimal dailyWithdraw;

    /**
     * 当日交易量
     */
    private BigDecimal dailyTradingVolume;

    /**
     * 链上余额（用于对账，仅加密货币）
     */
    private BigDecimal onChainBalance;

    /**
     * 对账差异（快照余额 - 链上余额）
     */
    private BigDecimal reconciliationDiff;

    /**
     * 是否已对账
     */
    private Boolean reconciled;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
