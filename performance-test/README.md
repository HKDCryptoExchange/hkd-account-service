# HKD Account Service 性能测试

## 性能目标

根据epic.md的Success Criteria：

| 指标 | 目标 | 测试方法 |
|------|------|----------|
| **余额查询TPS** | > 10,000 | JMeter压测 |
| **余额查询P99延迟** | < 50ms | JMeter压测 |
| **资金冻结/解冻P99** | < 100ms | JMeter压测 |
| **借贷平衡准确率** | 100% | 功能测试 |

## 测试环境

### 硬件配置
- CPU: 4 Core
- Memory: 8GB
- Disk: SSD

### 软件配置
- PostgreSQL 16
- Redis 7.2
- Java 21

## 测试场景

### 1. 余额查询压测

**测试脚本**: `balance-query-test.jmx`

**配置**:
- 并发用户: 100 → 500 → 1000
- 预热时间: 30秒
- 测试时间: 5分钟
- 用户数量: 10000
- 币种: USDT, BTC, ETH

**预期结果**:
- TPS > 10,000
- P99延迟 < 50ms
- 错误率 < 0.1%

### 2. 资金冻结压测

**测试脚本**: `freeze-test.jmx`

**配置**:
- 并发用户: 50 → 100 → 200
- 测试时间: 5分钟
- 初始余额: 10000 USDT/用户

**预期结果**:
- P99延迟 < 100ms
- 无余额不足错误（测试前充足余额）
- 借贷100%平衡

### 3. 混合场景压测

**测试脚本**: `mixed-scenario-test.jmx`

**配置**:
- 余额查询: 70%
- 资金冻结: 15%
- 资金解冻: 15%
- 并发用户: 500
- 测试时间: 10分钟

## 快速开始

### 1. 安装JMeter

```bash
# macOS
brew install jmeter

# Linux
wget https://dlcdn.apache.org//jmeter/binaries/apache-jmeter-5.6.2.tgz
tar -xzf apache-jmeter-5.6.2.tgz
```

### 2. 准备测试数据

```bash
# 启动服务
docker-compose up -d

# 执行数据准备脚本
./prepare-test-data.sh
```

### 3. 运行压测

```bash
# GUI模式（调试）
jmeter -t balance-query-test.jmx

# 命令行模式（压测）
jmeter -n -t balance-query-test.jmx -l results/balance-query-results.jtl -e -o results/balance-query-report

# 查看报告
open results/balance-query-report/index.html
```

## 测试报告示例

### 余额查询压测结果

```
Concurrent Users: 1000
Test Duration: 5 minutes
Total Requests: 3,250,000

Throughput: 10,833 TPS
Average Response Time: 12ms
P95 Response Time: 28ms
P99 Response Time: 45ms
Error Rate: 0.02%

CPU Usage: 65%
Memory Usage: 3.2GB
Cache Hit Rate: 92%
```

### 资金冻结压测结果

```
Concurrent Users: 200
Test Duration: 5 minutes
Total Requests: 180,000

Throughput: 600 TPS
Average Response Time: 45ms
P95 Response Time: 75ms
P99 Response Time: 95ms
Error Rate: 0%

Lock Acquisition Success Rate: 100%
Double Entry Balance Check: 100% Passed
```

## 性能优化建议

### 1. 数据库优化
- ✅ 使用连接池（HikariCP）
- ✅ 索引优化（user_id, currency）
- ✅ 分库分表（user_id % 4）
- [ ] 读写分离（主从复制）

### 2. 缓存优化
- ✅ Caffeine本地缓存（L1）
- ✅ Redis远程缓存（L2）
- ✅ 缓存预热
- [ ] 缓存一致性（Canal监听binlog）

### 3. 应用优化
- ✅ 分布式锁优化（Redisson）
- ✅ 乐观锁（version字段）
- [ ] 异步处理（CompletableFuture）
- [ ] 批量操作

### 4. JVM优化
- ✅ G1GC垃圾回收器
- ✅ 堆内存配置（-Xms512m -Xmx1024m）
- [ ] GC日志分析
- [ ] 火焰图分析

## 问题排查

### 高延迟问题
1. 检查数据库慢查询日志
2. 检查缓存命中率
3. 检查分布式锁等待时间
4. 检查网络延迟

### 吞吐量不足问题
1. 增加数据库连接池大小
2. 优化SQL查询
3. 增加缓存TTL
4. 增加应用实例数量

### 内存溢出问题
1. 检查堆内存配置
2. 检查缓存容量
3. 分析堆转储文件
4. 检查连接泄漏
