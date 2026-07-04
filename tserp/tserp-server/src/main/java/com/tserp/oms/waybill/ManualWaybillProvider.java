package com.tserp.oms.waybill;

import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * V1 手录面单：不自动取号，单号由打包员称重后录入
 *
 * @author tserp
 */
@Component
public class ManualWaybillProvider implements WaybillProvider {

    @Override
    public Optional<Waybill> create(Long orderId, String carrier) {
        return Optional.empty();
    }
}
