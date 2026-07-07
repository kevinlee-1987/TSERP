package com.tserp.channel.adapter.ali;

import cn.hutool.core.util.StrUtil;
import com.tserp.catalog.entity.BookCatalog;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 书目元数据 → 1688 类目属性(catProp) 映射。全字段发布：拿叶子类目 schema 后，
 * 按属性 label 关键字对到书目字段（作者/出版社/出版年/装帧/开本/页数…）逐一填。
 *
 * <p>取值策略（对齐 ec-kevinai cat-prop-mapper 的思路，books 用结构化字段替代 LLM 猜值）：
 * <ul>
 *   <li>可自定义(customizable)属性 → 直接填书目文本值。</li>
 *   <li>枚举属性 → 用书目值匹配候选 text；命中填 {value,text}。</li>
 *   <li>必填枚举但无法匹配 → 兜底填第一个候选，并登记候选清单供建品被拒(CHK_BASIC_ONEOF)时回退。</li>
 *   <li>非必填且书目无对应值 → 跳过（不发空值，避免校验报错）。</li>
 * </ul>
 *
 * @author tserp
 */
public final class BookCatPropMapper {

    private BookCatPropMapper() {
    }

    public record Result(Map<String, Object> catProp,
                         Map<String, List<Ali1688Schema.AttrOption>> candidates) {
    }

    /** label 关键字 → 书目取值。命中任一关键字即用该值。 */
    private record Rule(String[] keywords, java.util.function.Function<BookCatalog, String> value) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule(new String[]{"书名", "标题", "商品名称", "产品名称"}, BookCatalog::getTitle),
            new Rule(new String[]{"副标题"}, BookCatalog::getSubtitle),
            new Rule(new String[]{"作者", "著者", "编者"}, BookCatalog::getAuthor),
            new Rule(new String[]{"译者"}, BookCatalog::getTranslator),
            new Rule(new String[]{"出版社", "出版单位"}, BookCatalog::getPublisher),
            new Rule(new String[]{"isbn", "书号", "国际标准书号"}, BookCatalog::getIsbn13),
            new Rule(new String[]{"出版时间", "出版年", "出版日期", "年份"},
                    b -> b.getPubYear() == null ? null : String.valueOf(b.getPubYear())),
            new Rule(new String[]{"版次"}, BookCatalog::getEdition),
            new Rule(new String[]{"印次"}, BookCatalog::getImpression),
            new Rule(new String[]{"装帧", "装订"}, BookCatalog::getBinding),
            new Rule(new String[]{"开本"}, BookCatalog::getFormat),
            new Rule(new String[]{"页数", "页码"},
                    b -> b.getPages() == null ? null : String.valueOf(b.getPages())),
            new Rule(new String[]{"定价", "原价"},
                    b -> b.getOrigPrice() == null ? null : b.getOrigPrice().toPlainString())
    );

    /**
     * 按类目 schema 填 catProp。
     *
     * @param conditionGrade 品相/成色（对到「成色/新旧程度/品相」类属性）
     */
    public static Result build(Ali1688Schema.CategorySchema schema, BookCatalog book, String conditionGrade) {
        Map<String, Object> catProp = new LinkedHashMap<>();
        Map<String, List<Ali1688Schema.AttrOption>> candidates = new LinkedHashMap<>();

        for (Ali1688Schema.PropDef p : schema.catProps()) {
            String bookVal = resolve(p.label(), book, conditionGrade);
            boolean hasOptions = !p.options().isEmpty();

            if (!hasOptions) {
                // 无候选文本/日期属性：可自定义 或 必填（如出版日期/书号/书名/出版社）→ 有书目值就填（30 字上限）
                if ((p.customizable() || p.required()) && StrUtil.isNotBlank(bookVal)) {
                    catProp.put(p.name(), StrUtil.sub(bookVal, 0, 30));
                }
                continue;
            }

            // 枚举属性：先按书目值匹配候选 text
            Ali1688Schema.AttrOption matched = StrUtil.isBlank(bookVal) ? null : matchOption(p.options(), bookVal);
            if (matched != null) {
                catProp.put(p.name(), asValue(matched));
                candidates.put(p.name(), p.options());
            } else if (p.required()) {
                // 必填但无法匹配 → 兜底第一个候选，登记候选供回退
                catProp.put(p.name(), asValue(p.options().get(0)));
                candidates.put(p.name(), p.options());
            }
        }
        return new Result(catProp, candidates);
    }

    private static String resolve(String label, BookCatalog book, String conditionGrade) {
        if (StrUtil.isBlank(label)) {
            return null;
        }
        String low = label.toLowerCase();
        if (low.contains("成色") || low.contains("新旧") || low.contains("品相") || low.contains("二手")) {
            return conditionGrade;
        }
        for (Rule r : RULES) {
            for (String kw : r.keywords()) {
                if (low.contains(kw.toLowerCase())) {
                    return r.value().apply(book);
                }
            }
        }
        return null;
    }

    /** 候选匹配：优先精确相等，其次包含（双向）。 */
    private static Ali1688Schema.AttrOption matchOption(List<Ali1688Schema.AttrOption> options, String val) {
        String v = val.trim();
        for (Ali1688Schema.AttrOption o : options) {
            if (o.text() != null && o.text().trim().equalsIgnoreCase(v)) {
                return o;
            }
        }
        for (Ali1688Schema.AttrOption o : options) {
            String t = o.text() == null ? "" : o.text().trim();
            if (!t.isEmpty() && (t.contains(v) || v.contains(t))) {
                return o;
            }
        }
        return null;
    }

    /** 枚举 catProp 值结构：{value, text}。 */
    private static Map<String, Object> asValue(Ali1688Schema.AttrOption o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("value", o.value());
        if (o.text() != null) {
            m.put("text", o.text());
        }
        return m;
    }
}
