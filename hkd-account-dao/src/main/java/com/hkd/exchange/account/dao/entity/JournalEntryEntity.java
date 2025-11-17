package com.hkd.exchange.account.dao.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.hkd.exchange.account.api.enums.EntryType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 分录实体 - 复式记账的核心
 *
 * 复式记账原理：
 * 1. 每笔交易至少生成2条分录（借方和贷方）
 * 2. 借方总额 = 贷方总额（必须平衡）
 * 3. 借方(DEBIT)：资产增加、负债减少
 * 4. 贷方(CREDIT)：资产减少、负债增加
 *
 * 示例1 - 充值100 USDT：
 *   借：用户USDT账户 +100 USDT（资产增加）
 *   贷：系统USDT账户 -100 USDT（负债增加）
 *
 * 示例2 - 提现50 USDT（手续费5 USDT）：
 *   借：系统USDT账户 +55 USDT
 *   贷：用户USDT账户 -50 USDT
 *   贷：手续费账户 -5 USDT
 *
 * 示例3 - 交易买入1 BTC，花费40000 USDT，手续费10 USDT：
 *   借：用户BTC账户 +1 BTC
 *   借：手续费账户 +10 USDT
 *   贷：用户USDT账户 -40010 USDT
 *
 * @author HKD Exchange
 */
@Data
@TableName("journal_entries")
public class JournalEntryEntity {

    /**
     * 主键ID（雪花算法）
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 关联的交易ID（account_transactions.id）
     */
    private Long transactionId;

    /**
     * 账户ID（accounts.id）
     */
    private Long accountId;

    /**
     * 用户ID（冗余字段，便于查询）
     */
    private Long userId;

    /**
     * 分录类型（借方/贷方）
     */
    private EntryType entryType;

    /**
     * 币种
     */
    private String currency;

    /**
     * 金额（绝对值，DECIMAL(36,18)）
     */
    private BigDecimal amount;

    /**
     * 余额快照（操作后的账户余额）
     */
    private BigDecimal balanceSnapshot;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /**
     * 逻辑删除标志
     */
    @TableLogic
    private Boolean deleted;
}
