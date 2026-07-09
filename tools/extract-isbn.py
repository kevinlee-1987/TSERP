#!/usr/bin/env python3
# 从任意文本/CSV/dump 中抽取合法 ISBN-13，去重，输出「每行一个 ISBN」的 txt，
# 可直接粘贴/上传到 书目中心「批量导入 ISBN」。
#
# 用法:
#   python extract-isbn.py 输入文件1 [输入文件2 ...] [-o 输出.txt]
#   # 也支持管道: cat dump.txt | python extract-isbn.py -
#
# 说明: 只认 978/979 开头、校验位正确的 13 位 ISBN；中文书基本都是 9787 开头。

import re
import sys

# 978/979 后跟 10 位(允许中间有连字符/空格), 抽出后再校验
CANDIDATE = re.compile(r"97[89][\d\- ]{10,16}")


def valid_isbn13(isbn: str) -> bool:
    if len(isbn) != 13 or not isbn.isdigit():
        return False
    total = sum((1 if i % 2 == 0 else 3) * int(d) for i, d in enumerate(isbn))
    return total % 10 == 0


def iter_files(paths):
    if not paths:
        yield sys.stdin
        return
    for p in paths:
        if p == "-":
            yield sys.stdin
        else:
            yield open(p, encoding="utf-8", errors="ignore")


def main():
    args = sys.argv[1:]
    out_path = "isbn-list.txt"
    inputs = []
    i = 0
    while i < len(args):
        if args[i] == "-o":
            out_path = args[i + 1]
            i += 2
        else:
            inputs.append(args[i])
            i += 1

    seen = set()
    order = []
    scanned = 0
    for f in iter_files(inputs):
        for line in f:
            scanned += 1
            for m in CANDIDATE.finditer(line):
                digits = re.sub(r"\D", "", m.group())[:13]
                if valid_isbn13(digits) and digits not in seen:
                    seen.add(digits)
                    order.append(digits)
        if f is not sys.stdin:
            f.close()

    with open(out_path, "w", encoding="utf-8") as w:
        w.write("\n".join(order))

    cn = sum(1 for x in order if x.startswith("9787"))
    print(f"扫描行数: {scanned}")
    print(f"抽出合法 ISBN-13: {len(order)} 个 (其中 9787 中文书: {cn})")
    print(f"已写入: {out_path}")
    print("→ 打开书目中心「批量导入 ISBN」上传此文件即可。")


if __name__ == "__main__":
    main()
