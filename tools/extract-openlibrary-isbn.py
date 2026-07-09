#!/usr/bin/env python3
# 从 Open Library editions dump 流式抽取中文书 ISBN-13 清单。
#
# 输入: openlibrary editions dump（TSV，第5列为 JSON，含 isbn_13 / isbn_10）
#   下载: https://openlibrary.org/data/ol_dump_editions_latest.txt.gz  (~12.5GB gz)
# 输出: 每行一个 ISBN-13 的 txt，可直接喂 书目中心「批量导入 ISBN / import-file」。
#
# 用法:
#   python extract-openlibrary-isbn.py ol_dump_editions.txt.gz            # 默认只留 9787(中国大陆)
#   python extract-openlibrary-isbn.py dump.txt.gz -o isbn-cn.txt
#   python extract-openlibrary-isbn.py dump.txt.gz --prefix 9787,978962   # 大陆+港
#   python extract-openlibrary-isbn.py dump.txt.gz --all                  # 保留所有合法 978/979
#   gunzip -c dump.txt.gz | python extract-openlibrary-isbn.py -          # 管道(读 stdin 文本)
#
# 说明:
#   - 只信 JSON 里的 isbn_13 / isbn_10 字段（不在整行乱抓，避免误命中页码/oclc 等数字）。
#   - isbn_10 以 7 开头(中文书)会转成 978+7… 的 13 位；与 isbn_13 去重合并。
#   - 校验位全部重算校验，非法丢弃。

import gzip
import re
import sys

ISBN13_FIELD = re.compile(r'"isbn_13":\s*\[([^\]]*)\]')
ISBN10_FIELD = re.compile(r'"isbn_10":\s*\[([^\]]*)\]')
QUOTED = re.compile(r'"\s*([0-9Xx\-\s]{9,20})\s*"')


def valid_isbn13(s: str) -> bool:
    if len(s) != 13 or not s.isdigit():
        return False
    total = sum((1 if i % 2 == 0 else 3) * int(d) for i, d in enumerate(s))
    return total % 10 == 0


def isbn10_to_13(s: str) -> str | None:
    # s: 10 位(末位可能 X)。转 978 前缀 13 位并重算校验位。
    core = re.sub(r"[^0-9Xx]", "", s)
    if len(core) != 10:
        return None
    body = "978" + core[:9]
    if not body.isdigit():
        return None
    chk = (10 - sum((1 if i % 2 == 0 else 3) * int(d) for i, d in enumerate(body)) % 10) % 10
    return body + str(chk)


def clean_digits13(s: str) -> str:
    return re.sub(r"[^0-9]", "", s)[:13]


def open_input(path):
    if path == "-":
        return sys.stdin
    if path.endswith(".gz"):
        return gzip.open(path, "rt", encoding="utf-8", errors="ignore")
    return open(path, encoding="utf-8", errors="ignore")


def main():
    args = sys.argv[1:]
    out_path = "isbn-list.txt"
    prefixes = ("9787",)
    keep_all = False
    inputs = []
    i = 0
    while i < len(args):
        a = args[i]
        if a == "-o":
            out_path = args[i + 1]; i += 2
        elif a == "--prefix":
            prefixes = tuple(p.strip() for p in args[i + 1].split(",") if p.strip()); i += 2
        elif a == "--all":
            keep_all = True; i += 1
        else:
            inputs.append(a); i += 1
    if not inputs:
        inputs = ["-"]

    def wanted(isbn: str) -> bool:
        return keep_all or isbn.startswith(prefixes)

    seen = set()
    order = []
    scanned = 0
    from_13 = 0
    from_10 = 0

    for path in inputs:
        f = open_input(path)
        for line in f:
            scanned += 1
            if scanned % 2_000_000 == 0:
                sys.stderr.write(f"  ...已扫 {scanned:,} 行, 命中 {len(order):,}\n")
                sys.stderr.flush()
            # 只在 isbn 字段内取值
            m13 = ISBN13_FIELD.search(line)
            if m13:
                for q in QUOTED.findall(m13.group(1)):
                    isbn = clean_digits13(q)
                    if valid_isbn13(isbn) and wanted(isbn) and isbn not in seen:
                        seen.add(isbn); order.append(isbn); from_13 += 1
            m10 = ISBN10_FIELD.search(line)
            if m10:
                for q in QUOTED.findall(m10.group(1)):
                    isbn = isbn10_to_13(q)
                    if isbn and valid_isbn13(isbn) and wanted(isbn) and isbn not in seen:
                        seen.add(isbn); order.append(isbn); from_10 += 1
        if f is not sys.stdin:
            f.close()

    with open(out_path, "w", encoding="utf-8") as w:
        w.write("\n".join(order))
        if order:
            w.write("\n")

    cn = sum(1 for x in order if x.startswith("9787"))
    sys.stderr.write("\n")
    print(f"扫描行数(edition): {scanned:,}")
    print(f"抽出唯一 ISBN-13 : {len(order):,}  (isbn_13 字段 {from_13:,} / isbn_10 转换补 {from_10:,})")
    print(f"其中 9787 中文书 : {cn:,}")
    print(f"过滤规则         : {'全部 978/979' if keep_all else '前缀 ' + ','.join(prefixes)}")
    print(f"已写入           : {out_path}")


if __name__ == "__main__":
    main()
