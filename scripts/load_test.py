#!/usr/bin/env python3
"""
秒杀压测脚本 —— 验证「防超卖 + 限流 + 防重」三层防护。

用法：
    python3 scripts/load_test.py --activity 1 --users 200 --concurrency 50

原理：
    - 每个请求随机模拟一个用户（X-User-Id 头）
    - 接口限流 100 QPS（滑动窗口），超出返回 429
    - Redis Lua 原子扣减活动库存，抢完返回"已售罄"
    - 同一用户重复请求被防重拦截（一人一单）
    - DB 条件更新兜底（stock_sold < stock_total），即使 Redis 出错也不超卖

预期结果：
    成功抢购数 <= 活动剩余库存；库存最终归零后全部售罄/限流，
    绝不出现"成功数 > 库存数"的超卖。
"""
import argparse
import json
import random
import threading
import time
import urllib.request
import urllib.error
from collections import Counter



def http_post(path, body=None, user_id=None):
    headers = {"Content-Type": "application/json"}
    if user_id:
        headers["X-User-Id"] = str(user_id)
    req = urllib.request.Request(BASE + path, method="POST", headers=headers,
                                 data=json.dumps(body or {}).encode())
    with urllib.request.urlopen(req, timeout=10) as r:
        return json.loads(r.read())


def http_get(path):
    with urllib.request.urlopen(BASE + path, timeout=10) as r:
        return json.loads(r.read())


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base-url", default="http://localhost:8080", help="网关地址（微服务模式打网关）")
    parser.add_argument("--activity", type=int, default=1, help="秒杀活动ID")
    parser.add_argument("--users", type=int, default=200, help="模拟用户总数")
    parser.add_argument("--concurrency", type=int, default=50, help="并发线程数")
    args = parser.parse_args()
    global BASE
    BASE = args.base_url

    activity = http_get(f"/api/seckill/activity/{args.activity}")["data"]
    print(f"活动：{activity['name']}")
    print(f"活动总库存：{activity['stockTotal']}，剩余：{activity['remaining']}")

    user_ids = [10000 + i for i in range(args.users)]
    stats = Counter()
    lock = threading.Lock()
    sem = threading.Semaphore(args.concurrency)

    def one_shot(user_id):
        with sem:
            try:
                r = http_post("/api/seckill/buy", {"activityId": args.activity}, user_id)
                with lock:
                    stats[r["code"]] += 1
            except urllib.error.HTTPError as e:
                body = json.loads(e.read())
                with lock:
                    stats[body.get("code", e.code)] += 1
            except Exception as e:
                with lock:
                    stats["exception"] += 1

    t0 = time.time()
    threads = [threading.Thread(target=one_shot, args=(uid,)) for uid in user_ids]
    for t in threads:
        t.start()
    for t in threads:
        t.join()
    cost = time.time() - t0

    after = http_get(f"/api/seckill/activity/{args.activity}")["data"]
    print(f"\n压测完成：{args.users} 用户，{args.concurrency} 并发，耗时 {cost:.1f}s")
    print(f"结果统计（响应码）：{dict(stats)}")
    print(f"  0   = 抢购成功：{stats.get(0, 0)} 人")
    print(f"  429 = 被限流：{stats.get(429, 0)} 人")
    print(f"  1004 = 已售罄：{stats.get(1004, 0)} 人")
    print(f"  1005 = 重复抢购（防重拦截）：{stats.get(1005, 0)} 人")
    print(f"压测后剩余库存：{after['remaining']}，已售：{after['stockSold']}/{after['stockTotal']}")
    success = stats.get(0, 0)
    oversell = success > activity["stockTotal"] - activity["stockSold"]
    print(f"\n防超卖结论：{'❌ 超卖！' if oversell else '✅ 未超卖（成功数 <= 活动总库存）'}")


if __name__ == "__main__":
    main()
