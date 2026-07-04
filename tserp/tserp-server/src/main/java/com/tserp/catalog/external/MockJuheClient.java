package com.tserp.catalog.external;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/**
 * Mock 实现：内置少量样书命中，其余返回 empty（模拟真实 API 未收录 → 走待建档队列）。
 * 真实 HttpJuheClient 接入后置 tserp.juhe.mock=false。
 *
 * @author tserp
 */
@Component
@ConditionalOnProperty(name = "tserp.juhe.mock", havingValue = "true", matchIfMissing = true)
public class MockJuheClient implements JuheClient {

    private static final Map<String, JuheBook> SAMPLES = Map.of(
            "9787020002207", JuheBook.builder()
                    .isbn13("9787020002207").title("红楼梦")
                    .author("[清] 曹雪芹 著").publisher("人民文学出版社")
                    .edition("1").pubYear(1996).format("32开").binding("平装").pages(1606)
                    .origPrice(new BigDecimal("59.70"))
                    .summary("中国古典小说巅峰之作，程乙本校注。")
                    .build(),
            "9787536692930", JuheBook.builder()
                    .isbn13("9787536692930").title("三体")
                    .author("刘慈欣").publisher("重庆出版社")
                    .edition("1").pubYear(2008).format("32开").binding("平装").pages(302)
                    .origPrice(new BigDecimal("23.00"))
                    .summary("地球往事三部曲第一部。")
                    .build(),
            "9787544270878", JuheBook.builder()
                    .isbn13("9787544270878").title("百年孤独")
                    .author("[哥伦比亚] 加西亚·马尔克斯").translator("范晔").publisher("南海出版公司")
                    .edition("1").pubYear(2011).format("32开").binding("精装").pages(360)
                    .origPrice(new BigDecimal("39.50"))
                    .summary("魔幻现实主义文学代表作。")
                    .build()
    );

    @Override
    public Optional<JuheBook> fetchByIsbn(String isbn13) {
        return Optional.ofNullable(SAMPLES.get(isbn13));
    }
}
