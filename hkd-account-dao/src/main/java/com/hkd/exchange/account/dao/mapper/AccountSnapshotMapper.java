package com.hkd.exchange.account.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hkd.exchange.account.dao.entity.AccountSnapshotEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/**
 * 账户快照Mapper
 *
 * @author HKD Exchange
 */
@Mapper
public interface AccountSnapshotMapper extends BaseMapper<AccountSnapshotEntity> {

    /**
     * 查询用户指定日期的快照
     */
    @Select("SELECT * FROM account_snapshots WHERE user_id = #{userId} AND snapshot_date = #{snapshotDate} ORDER BY created_at DESC")
    List<AccountSnapshotEntity> selectByUserIdAndDate(@Param("userId") Long userId,
                                                       @Param("snapshotDate") LocalDate snapshotDate);

    /**
     * 查询指定账户的最新快照
     */
    @Select("SELECT * FROM account_snapshots WHERE account_id = #{accountId} ORDER BY snapshot_date DESC LIMIT 1")
    AccountSnapshotEntity selectLatestByAccountId(@Param("accountId") Long accountId);

    /**
     * 查询未对账的快照
     */
    @Select("SELECT * FROM account_snapshots WHERE reconciled = false ORDER BY snapshot_date ASC LIMIT #{limit}")
    List<AccountSnapshotEntity> selectUnreconciled(@Param("limit") Integer limit);
}
