package com.hkd.exchange.account.dao.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.hkd.exchange.account.api.enums.TransactionStatus;
import com.hkd.exchange.account.api.enums.TransactionType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 账户交易实体 - 业务层面的交易记录
 *
 * 设计要点：
 * 1. 记录业务层面的交易（充值、提现、交易等）
 * 2. 每笔交易关联多个JournalEntry（复式记账分录）
 * 3. 幂等性保证：business_id唯一索引
 * 4. 按月分表：account_transactions_202501
 *
 * @author HKD Exchange
 */
@Data
@TableName("account_transactions")
public class AccountTransactionEntity {

    /**
     * 主键ID（雪花算法）
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 业务ID（外部系统传入，用于幂等性）
     * 例如：充值txHash、提现申请ID、订单ID等
     */
    private String businessId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 交易类型
     */
    private TransactionType transactionType;

    /**
     * 币种
     */
    private String currency;

    /**
     * 交易金额（绝对值）
     */
    private BigDecimal amount;

    /**
     * 手续费
     */
    private BigDecimal fee;

    /**
     * 交易状态
     */
    private TransactionStatus status;

    /**
     * 交易前可用余额（用于审计）
     */
    private BigDecimal balanceBefore;

    /**
     * 交易后可用余额（用于审计）
     */
    private BigDecimal balanceAfter;

    /**
     * 备注信息（JSON格式，存储额外信息）
     */
    private String remark;

    /**
     * 关联的外部交易ID（链上txHash、订单ID等）
     */
    private String relatedTxId;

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
     * 完成时间
     */
    private LocalDateTime completedAt;

    /**
     * 逻辑删除标志
     */
    @TableLogic
    private Boolean deleted;
}
