package com.hkd.exchange.account.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hkd.exchange.account.api.enums.AccountType;
import com.hkd.exchange.account.dao.entity.AccountEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 账户Mapper
 *
 * @author HKD Exchange
 */
@Mapper
public interface AccountMapper extends BaseMapper<AccountEntity> {

    /**
     * 根据用户ID和币种查询账户
     * （使用FOR UPDATE锁定行，防止并发更新）
     */
    @Select("SELECT * FROM accounts WHERE user_id = #{userId} AND currency = #{currency} AND account_type = #{accountType} AND deleted = false FOR UPDATE")
    AccountEntity selectByUserIdAndCurrencyForUpdate(@Param("userId") Long userId,
                                                      @Param("currency") String currency,
                                                      @Param("accountType") AccountType accountType);

    /**
     * 根据用户ID查询所有账户
     */
    @Select("SELECT * FROM accounts WHERE user_id = #{userId} AND deleted = false ORDER BY created_at DESC")
    List<AccountEntity> selectByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID和账户类型查询账户列表
     */
    @Select("SELECT * FROM accounts WHERE user_id = #{userId} AND account_type = #{accountType} AND deleted = false ORDER BY created_at DESC")
    List<AccountEntity> selectByUserIdAndAccountType(@Param("userId") Long userId,
                                                      @Param("accountType") AccountType accountType);
}
