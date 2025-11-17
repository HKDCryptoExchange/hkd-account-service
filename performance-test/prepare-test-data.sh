#!/bin/bash

# ============================================================
# 性能测试数据准备脚本
# 为10000个用户准备测试数据
# ============================================================

set -e

BASE_URL="http://localhost:8002/api/v1/accounts"
USER_COUNT=10000
INITIAL_BALANCE=10000

echo "========================================="
echo "准备性能测试数据"
echo "========================================="
echo "用户数量: $USER_COUNT"
echo "初始余额: $INITIAL_BALANCE USDT"
echo ""

# 检查服务是否启动
echo "检查服务状态..."
if ! curl -s -f "$BASE_URL/../actuator/health" > /dev/null; then
    echo "错误: 服务未启动，请先启动服务"
    echo "docker-compose up -d"
    exit 1
fi

echo "服务已启动，开始准备数据..."
echo ""

# 为每个用户充值
for ((user_id=1; user_id<=USER_COUNT; user_id++)); do
    # 充值USDT
    business_id="perf_test_deposit_usdt_${user_id}"

    curl -s -X POST "$BASE_URL/../deposit" \
        -H "Content-Type: application/json" \
        -d "{
            \"businessId\": \"$business_id\",
            \"userId\": $user_id,
            \"currency\": \"USDT\",
            \"amount\": \"$INITIAL_BALANCE\"
        }" > /dev/null

    # 每100个用户显示一次进度
    if [ $((user_id % 100)) -eq 0 ]; then
        echo "已准备 $user_id / $USER_COUNT 用户..."
    fi
done

echo ""
echo "========================================="
echo "数据准备完成！"
echo "========================================="
echo "总用户数: $USER_COUNT"
echo "总余额: $((USER_COUNT * INITIAL_BALANCE)) USDT"
echo ""
echo "可以开始运行压测："
echo "jmeter -n -t balance-query-test.jmx -l results/results.jtl"
