package com.hkd.exchange.account.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hkd.exchange.account.dao.entity.AccountEntity;
import com.hkd.exchange.account.dao.entity.AccountSnapshotEntity;
import com.hkd.exchange.account.dao.mapper.AccountMapper;
import com.hkd.exchange.account.dao.mapper.AccountSnapshotMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 账户快照服务
 *
 * 功能：
 * 1. 每日凌晨2点生成所有账户快照
 * 2. 用于对账和审计
 * 3. 链上资产对账
 *
 * @author HKD Exchange
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SnapshotService {

    private final AccountMapper accountMapper;
    private final AccountSnapshotMapper snapshotMapper;

    /**
     * 生成所有账户快照
     * 定时任务调用：每日凌晨2点
     */
    @Transactional(rollbackFor = Exception.class)
    public int generateAllSnapshots() {
        LocalDate snapshotDate = LocalDate.now();
        log.info("开始生成账户快照: date={}", snapshotDate);

        // 查询所有账户
        LambdaQueryWrapper<AccountEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AccountEntity::getDeleted, false);
        List<AccountEntity> accounts = accountMapper.selectList(wrapper);

        int count = 0;
        for (AccountEntity account : accounts) {
            try {
                generateSnapshot(account, snapshotDate);
                count++;
            } catch (Exception e) {
                log.error("生成账户快照失败: accountId={}, error={}", account.getId(), e.getMessage(), e);
            }
        }

        log.info("账户快照生成完成: date={}, total={}, success={}", snapshotDate, accounts.size(), count);
        return count;
    }

    /**
     * 生成单个账户快照
     *
     * @param account 账户实体
     * @param snapshotDate 快照日期
     */
    @Transactional(rollbackFor = Exception.class)
    public void generateSnapshot(AccountEntity account, LocalDate snapshotDate) {
        // 检查是否已生成快照
        LambdaQueryWrapper<AccountSnapshotEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AccountSnapshotEntity::getAccountId, account.getId())
                .eq(AccountSnapshotEntity::getSnapshotDate, snapshotDate);

        AccountSnapshotEntity existingSnapshot = snapshotMapper.selectOne(wrapper);
        if (existingSnapshot != null) {
            log.debug("快照已存在，跳过: accountId={}, date={}", account.getId(), snapshotDate);
            return;
        }

        // 创建快照
        AccountSnapshotEntity snapshot = new AccountSnapshotEntity();
        snapshot.setSnapshotDate(snapshotDate);
        snapshot.setAccountId(account.getId());
        snapshot.setUserId(account.getUserId());
        snapshot.setAccountType(account.getAccountType());
        snapshot.setCurrency(account.getCurrency());
        snapshot.setAvailableBalance(account.getAvailableBalance());
        snapshot.setFrozenBalance(account.getFrozenBalance());
        snapshot.setTotalBalance(account.getTotalBalance());
        snapshot.setDailyDeposit(BigDecimal.ZERO);  // TODO: 统计当日充值
        snapshot.setDailyWithdraw(BigDecimal.ZERO);  // TODO: 统计当日提现
        snapshot.setDailyTradingVolume(BigDecimal.ZERO);  // TODO: 统计当日交易量
        snapshot.setOnChainBalance(null);  // TODO: 查询链上余额
        snapshot.setReconciliationDiff(null);
        snapshot.setReconciled(false);
        snapshot.setRemark("自动生成");

        snapshotMapper.insert(snapshot);

        log.debug("生成账户快照: accountId={}, userId={}, currency={}, balance={}",
                account.getId(), account.getUserId(), account.getCurrency(), account.getTotalBalance());
    }

    /**
     * 生成指定用户的快照
     *
     * @param userId 用户ID
     * @param snapshotDate 快照日期
     * @return 生成的快照数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int generateSnapshotsForUser(Long userId, LocalDate snapshotDate) {
        log.info("生成用户账户快照: userId={}, date={}", userId, snapshotDate);

        LambdaQueryWrapper<AccountEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AccountEntity::getUserId, userId)
                .eq(AccountEntity::getDeleted, false);

        List<AccountEntity> accounts = accountMapper.selectList(wrapper);

        int count = 0;
        for (AccountEntity account : accounts) {
            try {
                generateSnapshot(account, snapshotDate);
                count++;
            } catch (Exception e) {
                log.error("生成用户账户快照失败: userId={}, accountId={}, error={}",
                        userId, account.getId(), e.getMessage(), e);
            }
        }

        log.info("用户账户快照生成完成: userId={}, count={}", userId, count);
        return count;
    }

    /**
     * 查询用户指定日期的快照
     *
     * @param userId 用户ID
     * @param snapshotDate 快照日期
     * @return 快照列表
     */
    public List<AccountSnapshotEntity> getSnapshotsByUserIdAndDate(Long userId, LocalDate snapshotDate) {
        return snapshotMapper.selectByUserIdAndDate(userId, snapshotDate);
    }

    /**
     * 查询账户的最新快照
     *
     * @param accountId 账户ID
     * @return 最新快照
     */
    public AccountSnapshotEntity getLatestSnapshot(Long accountId) {
        return snapshotMapper.selectLatestByAccountId(accountId);
    }

    /**
     * 对账：比较快照余额与链上余额
     *
     * @param snapshotId 快照ID
     * @param onChainBalance 链上余额
     * @return 对账差异
     */
    @Transactional(rollbackFor = Exception.class)
    public BigDecimal reconcile(Long snapshotId, BigDecimal onChainBalance) {
        AccountSnapshotEntity snapshot = snapshotMapper.selectById(snapshotId);
        if (snapshot == null) {
            throw new IllegalArgumentException("快照不存在: " + snapshotId);
        }

        // 计算差异
        BigDecimal diff = snapshot.getTotalBalance().subtract(onChainBalance);
        snapshot.setOnChainBalance(onChainBalance);
        snapshot.setReconciliationDiff(diff);
        snapshot.setReconciled(true);

        snapshotMapper.updateById(snapshot);

        log.info("对账完成: snapshotId={}, totalBalance={}, onChainBalance={}, diff={}",
                snapshotId, snapshot.getTotalBalance(), onChainBalance, diff);

        return diff;
    }

    /**
     * 查询未对账的快照
     *
     * @param limit 数量限制
     * @return 未对账的快照列表
     */
    public List<AccountSnapshotEntity> getUnreconciledSnapshots(Integer limit) {
        return snapshotMapper.selectUnreconciled(limit);
    }
}
