#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
P0 验收压测（03 文档 §8 第 1、2 条）。纯标准库，无需第三方依赖。

  ①  POST /api/pda/scan       缓存命中 ≤300ms、冷查询 ≤2s
  ②  POST /api/pda/inbound/code-segment  20 并发发号，item_code 全局不重复

用法：
  python tools/loadtest_p0.py [--base http://localhost:8080] [--user admin] [--pwd admin123]
                              [--warm-iters 50] [--cold-iters 50]
                              [--conc 20] [--rounds 5] [--seg 100]
退出码 0=全过，1=有项不达标。
"""
import argparse
import concurrent.futures as cf
import json
import statistics
import sys
import time
import urllib.request
import urllib.error


def _req(base, path, token=None, method="POST", body=None, params=""):
    url = base.rstrip("/") + path + params
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("tserp-token", token)
    t0 = time.perf_counter()
    with urllib.request.urlopen(req, timeout=30) as resp:
        payload = json.loads(resp.read().decode("utf-8"))
    ms = (time.perf_counter() - t0) * 1000.0
    return payload, ms


def login(base, user, pwd):
    payload, _ = _req(base, "/api/pda/auth/login", body={"username": user, "password": pwd})
    if payload.get("code") != 0:
        raise SystemExit(f"登录失败: {payload.get('msg')}")
    return payload["data"]["token"]


def pct(vals, p):
    vals = sorted(vals)
    k = max(0, min(len(vals) - 1, int(round((p / 100.0) * (len(vals) - 1)))))
    return vals[k]


def scan_latency(base, token, code, iters):
    lat = []
    for _ in range(iters):
        _, ms = _req(base, "/api/pda/scan", token=token, body={"code": code, "type": "ISBN"})
        lat.append(ms)
    return lat


def bench_ac1(base, token, warm_iters, cold_iters):
    print("── ① scan 延时 ──")
    # 缓存命中：墨菲定律(已在 Redis L1)先预热一次再连测
    cached_isbn = "9787209124041"
    _req(base, "/api/pda/scan", token=token, body={"code": cached_isbn, "type": "ISBN"})
    warm = scan_latency(base, token, cached_isbn, warm_iters)

    # 冷查询：每次不同 ISBN（catalog/价格未命中→入队立即返回，不阻塞扫码）
    cold = []
    base_isbn = 9780000000000
    for i in range(cold_iters):
        code = str(base_isbn + i * 7 + 3)[:13]
        _, ms = _req(base, "/api/pda/scan", token=token, body={"code": code, "type": "ISBN"})
        cold.append(ms)

    warm_p95, warm_max = pct(warm, 95), max(warm)
    cold_p95, cold_max = pct(cold, 95), max(cold)
    print(f"  缓存命中 x{warm_iters}: p50={pct(warm,50):.0f} p95={warm_p95:.0f} max={warm_max:.0f} ms  (阈值 ≤300)")
    print(f"  冷查询   x{cold_iters}: p50={pct(cold,50):.0f} p95={cold_p95:.0f} max={cold_max:.0f} ms  (阈值 ≤2000)")
    ok = warm_p95 <= 300 and cold_p95 <= 2000
    print(f"  → {'PASS' if ok else 'FAIL'}")
    return ok


def bench_ac2(base, token, conc, rounds, seg):
    print("── ② 并发发号 item_code 唯一性 ──")
    errors = []

    def worker(_):
        codes = []
        for _ in range(rounds):
            try:
                payload, _ms = _req(base, "/api/pda/inbound/code-segment", token=token,
                                    method="POST", params=f"?count={seg}")
                if payload.get("code") != 0:
                    errors.append(payload.get("msg"))
                else:
                    codes.extend(payload["data"])
            except urllib.error.URLError as e:
                errors.append(str(e))
        return codes

    all_codes = []
    with cf.ThreadPoolExecutor(max_workers=conc) as ex:
        for codes in ex.map(worker, range(conc)):
            all_codes.extend(codes)

    total, uniq = len(all_codes), len(set(all_codes))
    dup = total - uniq
    expected = conc * rounds * seg
    print(f"  {conc} 并发 × {rounds} 轮 × {seg}/段：应发 {expected}，实收 {total}，去重后 {uniq}，重复 {dup}")
    if errors:
        print(f"  ⚠ {len(errors)} 次请求出错，样例: {errors[:2]}")
    ok = dup == 0 and total == expected and not errors
    print(f"  → {'PASS' if ok else 'FAIL'}")
    return ok


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--base", default="http://localhost:8080")
    ap.add_argument("--user", default="admin")
    ap.add_argument("--pwd", default="admin123")
    ap.add_argument("--warm-iters", type=int, default=50)
    ap.add_argument("--cold-iters", type=int, default=50)
    ap.add_argument("--conc", type=int, default=20)
    ap.add_argument("--rounds", type=int, default=5)
    ap.add_argument("--seg", type=int, default=100)
    args = ap.parse_args()

    print(f"目标 {args.base}，登录 {args.user} …")
    token = login(args.base, args.user, args.pwd)
    ok1 = bench_ac1(args.base, token, args.warm_iters, args.cold_iters)
    ok2 = bench_ac2(args.base, token, args.conc, args.rounds, args.seg)
    print("═" * 40)
    print(f"P0-① scan 延时: {'PASS' if ok1 else 'FAIL'}   P0-② item_code 并发唯一: {'PASS' if ok2 else 'FAIL'}")
    sys.exit(0 if (ok1 and ok2) else 1)


if __name__ == "__main__":
    main()
