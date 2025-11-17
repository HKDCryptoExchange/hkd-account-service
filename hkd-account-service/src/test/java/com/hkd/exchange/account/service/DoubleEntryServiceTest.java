package com.hkd.exchange.account.service;

import com.hkd.exchange.account.api.enums.TransactionType;
import com.hkd.exchange.account.dao.entity.AccountEntity;
import com.hkd.exchange.account.dao.entity.AccountTransactionEntity;
import com.hkd.exchange.account.dao.entity.JournalEntryEntity;
import com.hkd.exchange.account.dao.mapper.AccountMapper;
import com.hkd.exchange.account.dao.mapper.AccountTransactionMapper;
import com.hkd.exchange.account.dao.mapper.JournalEntryMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 复式记账服务测试
 *
 * @author HKD Exchange
 */
@ExtendWith(MockitoExtension.class)
class DoubleEntryServiceTest {

    @Mock
    private AccountMapper accountMapper;

    @Mock
    private AccountTransactionMapper transactionMapper;

    @Mock
    private JournalEntryMapper journalEntryMapper;

    @Mock
    private RedissonClient redissonClient;

    @Mock
    private RLock lock;

    @InjectMocks
    private DoubleEntryService doubleEntryService;

    private AccountEntity testAccount;

    @BeforeEach
    void setUp() {
        // 初始化测试账户
        testAccount = new AccountEntity();
        testAccount.setId(1L);
        testAccount.setUserId(1001L);
        testAccount.setCurrency("USDT");
        testAccount.setAvailableBalance(new BigDecimal("1000.00"));
        testAccount.setFrozenBalance(BigDecimal.ZERO);
        testAccount.setTotalBalance(new BigDecimal("1000.00"));
        testAccount.setVersion(0L);
    }

    @Test
    void testDeposit_Success() throws InterruptedException {
        // Given
        String businessId = "deposit_123";
        Long userId = 1001L;
        String currency = "USDT";
        BigDecimal amount = new BigDecimal("100.00");

        when(redissonClient.getLock(anyString())).thenReturn(lock);
        when(lock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        when(accountMapper.selectOne(any())).thenReturn(testAccount);
        when(transactionMapper.selectByBusinessId(businessId)).thenReturn(null);

        // When
        AccountTransactionEntity transaction = doubleEntryService.deposit(businessId, userId, currency, amount);

        // Then
        assertNotNull(transaction);
        assertEquals(TransactionType.DEPOSIT, transaction.getTransactionType());
        assertEquals(amount, transaction.getAmount());

        // 验证余额更新
        verify(accountMapper).updateById(argThat(account ->
                account.getAvailableBalance().compareTo(new BigDecimal("1100.00")) == 0
        ));

        // 验证分录保存
        verify(journalEntryMapper, atLeastOnce()).insert(any(JournalEntryEntity.class));

        // 验证锁释放
        verify(lock).unlock();
    }

    @Test
    void testDeposit_Idempotent() throws InterruptedException {
        // Given
        String businessId = "deposit_123";
        Long userId = 1001L;
        String currency = "USDT";
        BigDecimal amount = new BigDecimal("100.00");

        AccountTransactionEntity existingTx = new AccountTransactionEntity();
        existingTx.setId(100L);
        existingTx.setBusinessId(businessId);

        when(redissonClient.getLock(anyString())).thenReturn(lock);
        when(lock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        when(transactionMapper.selectByBusinessId(businessId)).thenReturn(existingTx);

        // When
        AccountTransactionEntity transaction = doubleEntryService.deposit(businessId, userId, currency, amount);

        // Then
        assertNotNull(transaction);
        assertEquals(existingTx.getId(), transaction.getId());

        // 验证没有创建新交易
        verify(transactionMapper, never()).insert(any());
        verify(lock).unlock();
    }

    @Test
    void testFreeze_Success() throws InterruptedException {
        // Given
        String businessId = "freeze_123";
        Long userId = 1001L;
        String currency = "USDT";
        BigDecimal amount = new BigDecimal("200.00");

        when(redissonClient.getLock(anyString())).thenReturn(lock);
        when(lock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        when(accountMapper.selectOne(any())).thenReturn(testAccount);
        when(transactionMapper.selectByBusinessId(businessId)).thenReturn(null);

        // When
        AccountTransactionEntity transaction = doubleEntryService.freeze(businessId, userId, currency, amount);

        // Then
        assertNotNull(transaction);
        assertEquals(TransactionType.FREEZE, transaction.getTransactionType());

        // 验证余额变化
        verify(accountMapper).updateById(argThat(account ->
                account.getAvailableBalance().compareTo(new BigDecimal("800.00")) == 0 &&
                        account.getFrozenBalance().compareTo(new BigDecimal("200.00")) == 0
        ));

        verify(lock).unlock();
    }

    @Test
    void testFreeze_InsufficientBalance() throws InterruptedException {
        // Given
        String businessId = "freeze_999";
        Long userId = 1001L;
        String currency = "USDT";
        BigDecimal amount = new BigDecimal("2000.00"); // 超过可用余额

        when(redissonClient.getLock(anyString())).thenReturn(lock);
        when(lock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        when(accountMapper.selectOne(any())).thenReturn(testAccount);
        when(transactionMapper.selectByBusinessId(businessId)).thenReturn(null);

        // When & Then
        assertThrows(IllegalStateException.class, () -> {
            doubleEntryService.freeze(businessId, userId, currency, amount);
        });

        verify(lock).unlock();
    }

    @Test
    void testUnfreeze_Success() throws InterruptedException {
        // Given
        String businessId = "unfreeze_123";
        Long userId = 1001L;
        String currency = "USDT";
        BigDecimal amount = new BigDecimal("50.00");

        // 设置冻结余额
        testAccount.setAvailableBalance(new BigDecimal("900.00"));
        testAccount.setFrozenBalance(new BigDecimal("100.00"));
        testAccount.setTotalBalance(new BigDecimal("1000.00"));

        when(redissonClient.getLock(anyString())).thenReturn(lock);
        when(lock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        when(accountMapper.selectOne(any())).thenReturn(testAccount);
        when(transactionMapper.selectByBusinessId(businessId)).thenReturn(null);

        // When
        AccountTransactionEntity transaction = doubleEntryService.unfreeze(businessId, userId, currency, amount);

        // Then
        assertNotNull(transaction);
        assertEquals(TransactionType.UNFREEZE, transaction.getTransactionType());

        // 验证余额变化
        verify(accountMapper).updateById(argThat(account ->
                account.getAvailableBalance().compareTo(new BigDecimal("950.00")) == 0 &&
                        account.getFrozenBalance().compareTo(new BigDecimal("50.00")) == 0
        ));

        verify(lock).unlock();
    }

    @Test
    void testVerifyTransactionBalance_Balanced() {
        // Given
        Long transactionId = 1L;
        when(journalEntryMapper.validateBalance(transactionId)).thenReturn(BigDecimal.ZERO);

        // When
        boolean balanced = doubleEntryService.verifyTransactionBalance(transactionId);

        // Then
        assertTrue(balanced);
    }

    @Test
    void testVerifyTransactionBalance_NotBalanced() {
        // Given
        Long transactionId = 2L;
        when(journalEntryMapper.validateBalance(transactionId)).thenReturn(new BigDecimal("10.00"));

        // When
        boolean balanced = doubleEntryService.verifyTransactionBalance(transactionId);

        // Then
        assertFalse(balanced);
    }

    @Test
    void testLockAcquisitionTimeout() throws InterruptedException {
        // Given
        String businessId = "deposit_timeout";
        Long userId = 1001L;
        String currency = "USDT";
        BigDecimal amount = new BigDecimal("100.00");

        when(redissonClient.getLock(anyString())).thenReturn(lock);
        when(lock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(false);

        // When & Then
        assertThrows(IllegalStateException.class, () -> {
            doubleEntryService.deposit(businessId, userId, currency, amount);
        });
    }
}
