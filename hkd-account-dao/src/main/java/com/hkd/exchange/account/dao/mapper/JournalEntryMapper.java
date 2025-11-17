package com.hkd.exchange.account.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hkd.exchange.account.dao.entity.JournalEntryEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;

/**
 * 分录Mapper
 *
 * @author HKD Exchange
 */
@Mapper
public interface JournalEntryMapper extends BaseMapper<JournalEntryEntity> {

    /**
     * 根据交易ID查询所有分录
     */
    @Select("SELECT * FROM journal_entries WHERE transaction_id = #{transactionId} AND deleted = false ORDER BY created_at ASC")
    List<JournalEntryEntity> selectByTransactionId(@Param("transactionId") Long transactionId);

    /**
     * 验证交易的借贷平衡
     * 返回差额（应该为0）
     */
    @Select("SELECT COALESCE(SUM(CASE WHEN entry_type = 'DEBIT' THEN amount ELSE -amount END), 0) " +
            "FROM journal_entries WHERE transaction_id = #{transactionId} AND deleted = false")
    BigDecimal validateBalance(@Param("transactionId") Long transactionId);

    /**
     * 根据账户ID查询分录历史
     */
    @Select("SELECT * FROM journal_entries WHERE account_id = #{accountId} AND deleted = false ORDER BY created_at DESC LIMIT #{limit}")
    List<JournalEntryEntity> selectByAccountId(@Param("accountId") Long accountId, @Param("limit") Integer limit);
}
