package com.tserp.infra.alert;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * @author tserp
 */
@Slf4j
@Service
public class LogAlertService implements AlertService {

    @Override
    public void alert(String title, String detail) {
        log.error("[告警] {} | {}", title, detail);
    }
}
