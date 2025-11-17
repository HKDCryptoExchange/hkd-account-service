package com.hkd.exchange.account.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hkd.exchange.account.api.dto.*;
import com.hkd.exchange.account.service.AccountService;
import com.hkd.exchange.account.service.DoubleEntryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 账户控制器
 *
 * ⚠️⚠️⚠️ 安全级别：最高 ⚠️⚠️⚠️
 *
 * @author HKD Exchange
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
@Validated
@Tag(name = "账户管理", description = "账户余额查询、冻结/解冻等操作")
public class AccountController {

    private final AccountService accountService;
    private final DoubleEntryService doubleEntryService;

    /**
     * 查询用户余额
     *
     * @param userId 用户ID
     * @param currency 币种
     * @return 余额信息
     */
    @GetMapping("/balance")
    @Operation(summary = "查询余额", description = "查询用户指定币种的余额")
    public Result<BalanceDTO> getBalance(
            @Parameter(description = "用户ID", required = true) @RequestParam Long userId,
            @Parameter(description = "币种", required = true) @RequestParam String currency) {
        log.info("查询余额: userId={}, currency={}", userId, currency);
        BalanceDTO balance = accountService.getBalance(userId, currency);
        return Result.success(balance);
    }

    /**
     * 查询用户所有余额
     *
     * @param userId 用户ID
     * @return 余额列表
     */
    @GetMapping("/balances")
    @Operation(summary = "查询所有余额", description = "查询用户所有币种的余额")
    public Result<List<BalanceDTO>> getAllBalances(
            @Parameter(description = "用户ID", required = true) @RequestParam Long userId) {
        log.info("查询所有余额: userId={}", userId);
        List<BalanceDTO> balances = accountService.getAllBalances(userId);
        return Result.success(balances);
    }

    /**
     * 查询账户详情
     *
     * @param userId 用户ID
     * @param currency 币种
     * @return 账户信息
     */
    @GetMapping("/detail")
    @Operation(summary = "查询账户详情", description = "查询用户指定币种的账户详情")
    public Result<AccountDTO> getAccount(
            @Parameter(description = "用户ID", required = true) @RequestParam Long userId,
            @Parameter(description = "币种", required = true) @RequestParam String currency) {
        log.info("查询账户详情: userId={}, currency={}", userId, currency);
        AccountDTO account = accountService.getAccount(userId, currency);
        if (account == null) {
            return Result.error(404, "账户不存在");
        }
        return Result.success(account);
    }

    /**
     * 查询用户所有账户
     *
     * @param userId 用户ID
     * @return 账户列表
     */
    @GetMapping("/list")
    @Operation(summary = "查询所有账户", description = "查询用户所有账户")
    public Result<List<AccountDTO>> getAllAccounts(
            @Parameter(description = "用户ID", required = true) @RequestParam Long userId) {
        log.info("查询所有账户: userId={}", userId);
        List<AccountDTO> accounts = accountService.getAllAccounts(userId);
        return Result.success(accounts);
    }

    /**
     * 冻结资金
     *
     * @param request 冻结请求
     * @return 交易记录
     */
    @PostMapping("/freeze")
    @Operation(summary = "冻结资金", description = "冻结用户指定币种的资金（订单冻结、提现冻结等场景）")
    public Result<TransactionDTO> freeze(@Valid @RequestBody FreezeRequest request) {
        log.info("冻结资金: businessId={}, userId={}, currency={}, amount={}",
                request.getBusinessId(), request.getUserId(), request.getCurrency(), request.getAmount());

        try {
            var transaction = doubleEntryService.freeze(
                    request.getBusinessId(),
                    request.getUserId(),
                    request.getCurrency(),
                    request.getAmount()
            );

            TransactionDTO dto = new TransactionDTO();
            dto.setId(transaction.getId());
            dto.setBusinessId(transaction.getBusinessId());
            dto.setUserId(transaction.getUserId());
            dto.setTransactionType(transaction.getTransactionType());
            dto.setCurrency(transaction.getCurrency());
            dto.setAmount(transaction.getAmount());
            dto.setStatus(transaction.getStatus());
            dto.setBalanceBefore(transaction.getBalanceBefore());
            dto.setBalanceAfter(transaction.getBalanceAfter());
            dto.setCreatedAt(transaction.getCreatedAt());

            return Result.success(dto);
        } catch (IllegalStateException e) {
            log.error("冻结资金失败: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("冻结资金异常", e);
            return Result.error(500, "冻结资金失败: " + e.getMessage());
        }
    }

    /**
     * 解冻资金
     *
     * @param request 解冻请求
     * @return 交易记录
     */
    @PostMapping("/unfreeze")
    @Operation(summary = "解冻资金", description = "解冻用户指定币种的资金（订单取消、提现失败等场景）")
    public Result<TransactionDTO> unfreeze(@Valid @RequestBody UnfreezeRequest request) {
        log.info("解冻资金: businessId={}, userId={}, currency={}, amount={}",
                request.getBusinessId(), request.getUserId(), request.getCurrency(), request.getAmount());

        try {
            var transaction = doubleEntryService.unfreeze(
                    request.getBusinessId(),
                    request.getUserId(),
                    request.getCurrency(),
                    request.getAmount()
            );

            TransactionDTO dto = new TransactionDTO();
            dto.setId(transaction.getId());
            dto.setBusinessId(transaction.getBusinessId());
            dto.setUserId(transaction.getUserId());
            dto.setTransactionType(transaction.getTransactionType());
            dto.setCurrency(transaction.getCurrency());
            dto.setAmount(transaction.getAmount());
            dto.setStatus(transaction.getStatus());
            dto.setBalanceBefore(transaction.getBalanceBefore());
            dto.setBalanceAfter(transaction.getBalanceAfter());
            dto.setCreatedAt(transaction.getCreatedAt());

            return Result.success(dto);
        } catch (IllegalStateException e) {
            log.error("解冻资金失败: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("解冻资金异常", e);
            return Result.error(500, "解冻资金失败: " + e.getMessage());
        }
    }

    /**
     * 分页查询交易记录
     *
     * @param userId 用户ID
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return 交易记录分页
     */
    @GetMapping("/transactions")
    @Operation(summary = "查询交易记录", description = "分页查询用户的交易记录")
    public Result<IPage<TransactionDTO>> getTransactions(
            @Parameter(description = "用户ID", required = true) @RequestParam Long userId,
            @Parameter(description = "页码", required = true) @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "每页数量", required = true) @RequestParam(defaultValue = "20") Integer pageSize) {
        log.info("查询交易记录: userId={}, pageNum={}, pageSize={}", userId, pageNum, pageSize);
        IPage<TransactionDTO> transactions = accountService.getTransactions(userId, pageNum, pageSize);
        return Result.success(transactions);
    }

    /**
     * 根据币种分页查询交易记录
     *
     * @param userId 用户ID
     * @param currency 币种
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return 交易记录分页
     */
    @GetMapping("/transactions/currency")
    @Operation(summary = "按币种查询交易记录", description = "分页查询用户指定币种的交易记录")
    public Result<IPage<TransactionDTO>> getTransactionsByCurrency(
            @Parameter(description = "用户ID", required = true) @RequestParam Long userId,
            @Parameter(description = "币种", required = true) @RequestParam String currency,
            @Parameter(description = "页码", required = true) @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "每页数量", required = true) @RequestParam(defaultValue = "20") Integer pageSize) {
        log.info("按币种查询交易记录: userId={}, currency={}, pageNum={}, pageSize={}",
                userId, currency, pageNum, pageSize);
        IPage<TransactionDTO> transactions = accountService.getTransactionsByCurrency(userId, currency, pageNum, pageSize);
        return Result.success(transactions);
    }

    /**
     * 根据业务ID查询交易
     *
     * @param businessId 业务ID
     * @return 交易记录
     */
    @GetMapping("/transaction/{businessId}")
    @Operation(summary = "根据业务ID查询交易", description = "根据业务ID查询交易记录（幂等性查询）")
    public Result<TransactionDTO> getTransactionByBusinessId(
            @Parameter(description = "业务ID", required = true) @PathVariable String businessId) {
        log.info("根据业务ID查询交易: businessId={}", businessId);
        TransactionDTO transaction = accountService.getTransactionByBusinessId(businessId);
        if (transaction == null) {
            return Result.error(404, "交易不存在");
        }
        return Result.success(transaction);
    }

    /**
     * 验证交易借贷平衡
     *
     * @param transactionId 交易ID
     * @return 是否平衡
     */
    @GetMapping("/transaction/{transactionId}/verify")
    @Operation(summary = "验证交易借贷平衡", description = "验证指定交易的借贷是否平衡（复式记账验证）")
    public Result<Boolean> verifyTransactionBalance(
            @Parameter(description = "交易ID", required = true) @PathVariable Long transactionId) {
        log.info("验证交易借贷平衡: transactionId={}", transactionId);
        boolean balanced = doubleEntryService.verifyTransactionBalance(transactionId);
        return Result.success(balanced);
    }
}
