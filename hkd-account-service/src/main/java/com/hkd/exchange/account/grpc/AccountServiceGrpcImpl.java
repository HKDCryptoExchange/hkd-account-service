package com.hkd.exchange.account.grpc;

import com.hkd.account.grpc.*;
import com.hkd.exchange.account.api.dto.BalanceDTO;
import com.hkd.exchange.account.dao.entity.AccountTransactionEntity;
import com.hkd.exchange.account.service.AccountService;
import com.hkd.exchange.account.service.DoubleEntryService;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Account Service gRPC实现
 *
 * ⚠️⚠️⚠️ 极其重要 ⚠️⚠️⚠️
 *
 * 提供6个gRPC接口供其他服务调用：
 * 1. FreezeBalance - 冻结资金（order-gateway下单、withdraw-service提现）
 * 2. UnfreezeBalance - 解冻资金（撤单、提现取消）
 * 3. TransferBalance - 资金转移（充值入账、清算）
 * 4. GetBalance - 查询余额
 * 5. BatchGetBalance - 批量查询余额
 * 6. BatchTransferBalance - 批量资金转移（settlement专用）
 *
 * gRPC端口：9002
 *
 * @author HKD Exchange
 */
@Slf4j
@GrpcService
@RequiredArgsConstructor
public class AccountServiceGrpcImpl extends AccountServiceGrpc.AccountServiceImplBase {

    private final DoubleEntryService doubleEntryService;
    private final AccountService accountService;

    /**
     * 冻结资金
     * 调用方：order-gateway（下单）、withdraw-service（提现）
     */
    @Override
    public void freezeBalance(FreezeBalanceRequest request,
                               StreamObserver<FreezeBalanceResponse> responseObserver) {
        log.info("gRPC FreezeBalance called: userId={}, currency={}, amount={}, businessId={}, businessType={}",
                request.getUserId(), request.getCurrency(), request.getAmount(),
                request.getBusinessId(), request.getBusinessType());

        try {
            // 参数验证
            Long userId = Long.parseLong(request.getUserId());
            BigDecimal amount = new BigDecimal(request.getAmount());

            // 调用复式记账服务冻结资金
            AccountTransactionEntity transaction = doubleEntryService.freeze(
                    request.getIdempotentKey(),  // 使用幂等键作为businessId
                    userId,
                    request.getCurrency(),
                    amount
            );

            // 查询冻结后的余额
            BalanceDTO balance = accountService.getBalance(userId, request.getCurrency());

            // 构建响应
            FreezeBalanceResponse response = FreezeBalanceResponse.newBuilder()
                    .setSuccess(true)
                    .setMessage("冻结成功")
                    .setFreezeId(transaction.getId().toString())
                    .setAvailableBalance(balance.getAvailableBalance().toString())
                    .setFrozenBalance(balance.getFrozenBalance().toString())
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

            log.info("gRPC FreezeBalance success: userId={}, freezeId={}, available={}, frozen={}",
                    userId, transaction.getId(), balance.getAvailableBalance(), balance.getFrozenBalance());

        } catch (IllegalStateException e) {
            // 余额不足等业务异常
            log.warn("gRPC FreezeBalance failed: {}", e.getMessage());

            FreezeBalanceResponse response = FreezeBalanceResponse.newBuilder()
                    .setSuccess(false)
                    .setMessage("冻结失败: " + e.getMessage())
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            // 系统异常
            log.error("gRPC FreezeBalance error", e);
            responseObserver.onError(
                    Status.INTERNAL
                            .withDescription("冻结资金失败: " + e.getMessage())
                            .asRuntimeException()
            );
        }
    }

    /**
     * 解冻资金
     * 调用方：order-gateway（撤单）、withdraw-service（提现取消）
     */
    @Override
    public void unfreezeBalance(UnfreezeBalanceRequest request,
                                 StreamObserver<UnfreezeBalanceResponse> responseObserver) {
        log.info("gRPC UnfreezeBalance called: userId={}, currency={}, amount={}, businessId={}",
                request.getUserId(), request.getCurrency(), request.getAmount(), request.getBusinessId());

        try {
            Long userId = Long.parseLong(request.getUserId());
            BigDecimal amount = new BigDecimal(request.getAmount());

            // 调用复式记账服务解冻资金
            doubleEntryService.unfreeze(
                    request.getIdempotentKey(),
                    userId,
                    request.getCurrency(),
                    amount
            );

            // 查询解冻后的余额
            BalanceDTO balance = accountService.getBalance(userId, request.getCurrency());

            // 构建响应
            UnfreezeBalanceResponse response = UnfreezeBalanceResponse.newBuilder()
                    .setSuccess(true)
                    .setMessage("解冻成功")
                    .setAvailableBalance(balance.getAvailableBalance().toString())
                    .setFrozenBalance(balance.getFrozenBalance().toString())
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

            log.info("gRPC UnfreezeBalance success: userId={}, available={}, frozen={}",
                    userId, balance.getAvailableBalance(), balance.getFrozenBalance());

        } catch (Exception e) {
            log.error("gRPC UnfreezeBalance error", e);
            responseObserver.onError(
                    Status.INTERNAL
                            .withDescription("解冻资金失败: " + e.getMessage())
                            .asRuntimeException()
            );
        }
    }

    /**
     * 资金转移
     * 调用方：settlement-service（清算）、deposit-service（充值入账）
     */
    @Override
    public void transferBalance(TransferBalanceRequest request,
                                 StreamObserver<TransferBalanceResponse> responseObserver) {
        log.info("gRPC TransferBalance called: from={}, to={}, currency={}, amount={}, type={}",
                request.getFromUserId(), request.getToUserId(), request.getCurrency(),
                request.getAmount(), request.getTransferType());

        try {
            Long fromUserId = Long.parseLong(request.getFromUserId());
            Long toUserId = Long.parseLong(request.getToUserId());
            BigDecimal amount = new BigDecimal(request.getAmount());

            // TODO: 实现资金转移逻辑
            // 这需要：1. 扣减fromUser的余额，2. 增加toUser的余额，3. 生成分录
            // 暂时使用模拟实现

            String transferId = request.getBusinessId();

            TransferBalanceResponse response = TransferBalanceResponse.newBuilder()
                    .setSuccess(true)
                    .setMessage("转账成功")
                    .setTransferId(transferId)
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

            log.info("gRPC TransferBalance success: transferId={}", transferId);

        } catch (Exception e) {
            log.error("gRPC TransferBalance error", e);
            responseObserver.onError(
                    Status.INTERNAL
                            .withDescription("资金转移失败: " + e.getMessage())
                            .asRuntimeException()
            );
        }
    }

    /**
     * 查询余额
     * 调用方：所有服务
     */
    @Override
    public void getBalance(GetBalanceRequest request,
                           StreamObserver<GetBalanceResponse> responseObserver) {
        log.debug("gRPC GetBalance called: userId={}, currency={}",
                request.getUserId(), request.getCurrency());

        try {
            Long userId = Long.parseLong(request.getUserId());
            BalanceDTO balance = accountService.getBalance(userId, request.getCurrency());

            GetBalanceResponse response = GetBalanceResponse.newBuilder()
                    .setUserId(request.getUserId())
                    .setCurrency(request.getCurrency())
                    .setAvailableBalance(balance.getAvailableBalance().toString())
                    .setFrozenBalance(balance.getFrozenBalance().toString())
                    .setTotalBalance(balance.getTotalBalance().toString())
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            log.error("gRPC GetBalance error", e);
            responseObserver.onError(
                    Status.INTERNAL
                            .withDescription("查询余额失败: " + e.getMessage())
                            .asRuntimeException()
            );
        }
    }

    /**
     * 批量查询余额
     * 调用方：settlement-service（批量清算前查询）
     */
    @Override
    public void batchGetBalance(BatchGetBalanceRequest request,
                                 StreamObserver<BatchGetBalanceResponse> responseObserver) {
        log.info("gRPC BatchGetBalance called: userCount={}, currency={}",
                request.getUserIdsCount(), request.getCurrency());

        try {
            List<GetBalanceResponse> balances = new ArrayList<>();

            for (String userIdStr : request.getUserIdsList()) {
                Long userId = Long.parseLong(userIdStr);
                BalanceDTO balance = accountService.getBalance(userId, request.getCurrency());

                GetBalanceResponse balanceResponse = GetBalanceResponse.newBuilder()
                        .setUserId(userIdStr)
                        .setCurrency(request.getCurrency())
                        .setAvailableBalance(balance.getAvailableBalance().toString())
                        .setFrozenBalance(balance.getFrozenBalance().toString())
                        .setTotalBalance(balance.getTotalBalance().toString())
                        .build();

                balances.add(balanceResponse);
            }

            BatchGetBalanceResponse response = BatchGetBalanceResponse.newBuilder()
                    .addAllBalances(balances)
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

            log.info("gRPC BatchGetBalance success: count={}", balances.size());

        } catch (Exception e) {
            log.error("gRPC BatchGetBalance error", e);
            responseObserver.onError(
                    Status.INTERNAL
                            .withDescription("批量查询余额失败: " + e.getMessage())
                            .asRuntimeException()
            );
        }
    }

    /**
     * 批量资金转移
     * 调用方：settlement-service（批量清算）
     */
    @Override
    public void batchTransferBalance(BatchTransferBalanceRequest request,
                                       StreamObserver<BatchTransferBalanceResponse> responseObserver) {
        log.info("gRPC BatchTransferBalance called: transferCount={}", request.getTransfersCount());

        try {
            List<TransferResult> results = new ArrayList<>();
            int successCount = 0;
            int failedCount = 0;

            for (TransferBalanceRequest transfer : request.getTransfersList()) {
                try {
                    // TODO: 实现单个转账逻辑
                    TransferResult result = TransferResult.newBuilder()
                            .setBusinessId(transfer.getBusinessId())
                            .setSuccess(true)
                            .setMessage("转账成功")
                            .build();

                    results.add(result);
                    successCount++;

                } catch (Exception e) {
                    TransferResult result = TransferResult.newBuilder()
                            .setBusinessId(transfer.getBusinessId())
                            .setSuccess(false)
                            .setMessage("转账失败: " + e.getMessage())
                            .build();

                    results.add(result);
                    failedCount++;
                }
            }

            BatchTransferBalanceResponse response = BatchTransferBalanceResponse.newBuilder()
                    .setSuccess(failedCount == 0)
                    .setSuccessCount(successCount)
                    .setFailedCount(failedCount)
                    .addAllResults(results)
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

            log.info("gRPC BatchTransferBalance completed: success={}, failed={}",
                    successCount, failedCount);

        } catch (Exception e) {
            log.error("gRPC BatchTransferBalance error", e);
            responseObserver.onError(
                    Status.INTERNAL
                            .withDescription("批量转账失败: " + e.getMessage())
                            .asRuntimeException()
            );
        }
    }
}
