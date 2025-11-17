package com.hkd.exchange.account.task;

import com.hkd.exchange.account.service.SnapshotService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 账户快照定时任务
 *
 * 调度策略：
 * - 每日凌晨2点执行
 * - 生成所有账户的快照
 * - 用于对账和审计
 *
 * @author HKD Exchange
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SnapshotTask {

    private final SnapshotService snapshotService;

    /**
     * 每日凌晨2点生成账户快照
     * Cron表达式：0 0 2 * * ?
     */
    @Scheduled(cron = "${hkd.account.snapshot-cron:0 0 2 * * ?}")
    public void generateDailySnapshot() {
        long startTime = System.currentTimeMillis();
        log.info("========== 开始执行账户快照定时任务 ==========");

        try {
            int count = snapshotService.generateAllSnapshots();
            long duration = System.currentTimeMillis() - startTime;

            log.info("========== 账户快照定时任务执行完成 ==========");
            log.info("生成快照数量: {}", count);
            log.info("执行耗时: {}ms", duration);
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            log.error("========== 账户快照定时任务执行失败 ==========");
            log.error("执行耗时: {}ms", duration);
            log.error("错误信息: {}", e.getMessage(), e);
        }
    }

    /**
     * 每小时检查未对账的快照（仅演示，实际环境可能不需要）
     * Cron表达式：0 0 * * * ?
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void checkUnreconciledSnapshots() {
        log.debug("检查未对账的快照");

        try {
            var unreconciledSnapshots = snapshotService.getUnreconciledSnapshots(100);
            if (!unreconciledSnapshots.isEmpty()) {
                log.warn("发现 {} 个未对账的快照", unreconciledSnapshots.size());
                // TODO: 发送告警通知
            }
        } catch (Exception e) {
            log.error("检查未对账快照失败", e);
        }
    }
}
