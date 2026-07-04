package com.tserp.pricing.provider;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 第三方价格 API Mock：按 ISBN 散列生成稳定伪价格（同一 ISBN 每次一致，便于测试）。
 * 选型后实现真实 ThirdPartyPriceProvider 并置 tserp.price-source.third-party.mock=false。
 *
 * @author tserp
 */
@Component
@ConditionalOnProperty(name = "tserp.price-source.third-party.mock", havingValue = "true", matchIfMissing = true)
public class ThirdPartyMockPriceProvider implements PriceSourceProvider {

    @Override
    public Optional<PriceInfo> fetch(String isbn13) {
        int hash = Math.abs(isbn13.hashCode());
        // 模拟约 10% ISBN 孔网无在售
        if (hash % 10 == 3) {
            return Optional.empty();
        }
        BigDecimal median = BigDecimal.valueOf(5 + hash % 60)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal min = median.multiply(new BigDecimal("0.6")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal max = median.multiply(new BigDecimal("2.5")).setScale(2, RoundingMode.HALF_UP);
        int onSale = hash % 40;
        return Optional.of(PriceInfo.builder()
                .isbn13(isbn13)
                .minPrice(min).medianPrice(median).maxPrice(max)
                .onSaleCount(onSale)
                .source("mock")
                .capturedAt(LocalDateTime.now())
                .build());
    }

    @Override
    public int priority() {
        return 1;
    }

    @Override
    public boolean available() {
        return true;
    }
}
