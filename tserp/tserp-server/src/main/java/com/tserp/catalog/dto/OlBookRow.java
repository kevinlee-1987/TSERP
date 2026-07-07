package com.tserp.catalog.dto;

/**
 * Open Library 书目回填行（extract-openlibrary-books.py 产出的 TSV 一行）。
 * 覆盖策略 fill-if-blank：只填 book_catalog 空缺/占位字段。
 *
 * @author tserp
 */
public record OlBookRow(
        String isbn13,
        String title,
        String author,
        String publisher,
        Integer pubYear,
        Integer pages,
        String coverUrl
) {
}
