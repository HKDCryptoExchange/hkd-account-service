package com.hkd.exchange.account.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hkd.exchange.account.api.enums.TransactionStatus;
import com.hkd.exchange.account.api.enums.TransactionType;
import com.hkd.exchange.account.dao.entity.AccountTransactionEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 账户交易Mapper
 *
 * @author HKD Exchange
 */
@Mapper
public interface AccountTransactionMapper extends BaseMapper<AccountTransactionEntity> {

    /**
     * 根据业务ID查询交易（幂等性检查）
     */
    @Select("SELECT * FROM account_transactions WHERE business_id = #{businessId} AND deleted = false LIMIT 1")
    AccountTransactionEntity selectByBusinessId(@Param("businessId") String businessId);

    /**
     * 分页查询用户交易记录
     */
    @Select("SELECT * FROM account_transactions WHERE user_id = #{userId} AND deleted = false ORDER BY created_at DESC")
    IPage<AccountTransactionEntity> selectPageByUserId(Page<?> page, @Param("userId") Long userId);

    /**
     * 分页查询用户指定类型的交易记录
     */
    @Select("SELECT * FROM account_transactions WHERE user_id = #{userId} AND transaction_type = #{transactionType} AND deleted = false ORDER BY created_at DESC")
    IPage<AccountTransactionEntity> selectPageByUserIdAndType(Page<?> page,
                                                               @Param("userId") Long userId,
                                                               @Param("transactionType") TransactionType transactionType);

    /**
     * 分页查询用户指定币种的交易记录
     */
    @Select("SELECT * FROM account_transactions WHERE user_id = #{userId} AND currency = #{currency} AND deleted = false ORDER BY created_at DESC")
    IPage<AccountTransactionEntity> selectPageByUserIdAndCurrency(Page<?> page,
                                                                   @Param("userId") Long userId,
                                                                   @Param("currency") String currency);

    /**
     * 查询待处理交易
     */
    @Select("SELECT * FROM account_transactions WHERE status = #{status} AND deleted = false ORDER BY created_at ASC LIMIT #{limit}")
    IPage<AccountTransactionEntity> selectByStatus(Page<?> page,
                                                    @Param("status") TransactionStatus status,
                                                    @Param("limit") Integer limit);
}
