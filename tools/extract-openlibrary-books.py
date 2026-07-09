#!/usr/bin/env python3
# 从 Open Library editions dump 抽取中文书(9787 ISBN)的书目字段，输出 TSV 供 book_catalog 回填。
# 用法: python extract-openlibrary-books.py <ol_dump_editions.txt.gz> <out.tsv>
#
# editions dump 每行: type<TAB>key<TAB>revision<TAB>last_modified<TAB>{JSON}
# JSON 关键字段: isbn_13[], title, by_statement, publishers[], publish_date, number_of_pages, covers[], physical_format
# 注意: authors 是 /authors/OLxxx 键(名字要 join authors dump)，故作者用 by_statement 文本兜底。
# 封面: covers[0] 是 OL 封面 id → https://covers.openlibrary.org/b/id/{id}-L.jpg (公开、无热链保护)

import sys, gzip, json, re

YEAR = re.compile(r'(1[5-9]\d{2}|20\d{2})')


def year_of(s):
    if not s:
        return ''
    m = YEAR.search(str(s))
    return m.group(1) if m else ''


def clean(s):
    if not s:
        return ''
    return re.sub(r'\s+', ' ', str(s)).replace('\t', ' ').strip()[:120]


def main():
    src, out = sys.argv[1], sys.argv[2]
    seen = set()
    n_line = n_out = 0
    with gzip.open(src, 'rt', encoding='utf-8', errors='replace') as f, \
         open(out, 'w', encoding='utf-8', newline='') as w:
        w.write('isbn13\ttitle\tauthor\tpublisher\tpubYear\tpages\tcoverUrl\n')
        for line in f:
            n_line += 1
            if n_line % 1000000 == 0:
                sys.stderr.write(f'  scanned {n_line:,} lines, emitted {n_out:,}\n')
                sys.stderr.flush()
            tab = line.rfind('\t')
            if tab < 0:
                continue
            try:
                d = json.loads(line[tab + 1:])
            except Exception:
                continue
            isbns = d.get('isbn_13') or []
            if not isbns:
                continue
            title = clean(d.get('title'))
            if not title:
                continue
            author = clean(d.get('by_statement'))
            pubs = d.get('publishers') or []
            publisher = clean(pubs[0]) if pubs else ''
            pub_year = year_of(d.get('publish_date'))
            pages = d.get('number_of_pages')
            pages = str(pages) if isinstance(pages, int) and 0 < pages < 100000 else ''
            covers = d.get('covers') or []
            cover = ''
            if covers and isinstance(covers[0], int) and covers[0] > 0:
                cover = f'https://covers.openlibrary.org/b/id/{covers[0]}-L.jpg'
            for isbn in isbns:
                isbn = re.sub(r'[^0-9Xx]', '', str(isbn))
                if len(isbn) != 13 or not isbn.startswith('9787') or isbn in seen:
                    continue
                seen.add(isbn)
                w.write(f'{isbn}\t{title}\t{author}\t{publisher}\t{pub_year}\t{pages}\t{cover}\n')
                n_out += 1
    sys.stderr.write(f'DONE: {n_line:,} lines, {n_out:,} unique 9787 books written to {out}\n')


if __name__ == '__main__':
    main()
