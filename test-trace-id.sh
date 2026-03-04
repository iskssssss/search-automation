#!/bin/bash

echo "=== 测试 TraceID 功能 ==="
echo ""

# 清空日志文件
echo "清空日志文件..."
> logs/search-automation.log

# 启动应用（后台运行）
echo "启动应用..."
mvn spring-boot:run -pl search-boot -Dmaven.test.skip=true > /dev/null 2>&1 &
APP_PID=$!

echo "等待应用启动（30秒）..."
sleep 30

# 检查应用是否启动成功
if ! curl -s http://localhost:8080/actuator/health > /dev/null 2>&1; then
    echo "应用启动失败或未完全启动"
    kill $APP_PID 2>/dev/null
    exit 1
fi

echo "应用启动成功！"
echo ""

# 发送测试请求
echo "=== 测试 1: 不带 Trace ID 的请求 ==="
curl -s -X GET "http://localhost:8080/api/engines" -H "Content-Type: application/json" > /dev/null
echo "请求已发送"
sleep 2

echo ""
echo "=== 测试 2: 带自定义 Trace ID 的请求 ==="
curl -s -X GET "http://localhost:8080/api/engines" \
  -H "Content-Type: application/json" \
  -H "X-Trace-Id: trace-test-12345" \
  -H "X-User-Id: user-001" \
  -H "X-Source: test-script" > /dev/null
echo "请求已发送"
sleep 2

echo ""
echo "=== 查看日志中的 TraceID ==="
echo ""
grep -E "\[trace-" logs/search-automation.log | tail -10

echo ""
echo "=== 查看完整的 HTTP 请求日志 ==="
echo ""
grep "HTTP 请求" logs/search-automation.log | tail -5

echo ""
echo "测试完成！停止应用..."
kill $APP_PID 2>/dev/null

echo "Done!"
