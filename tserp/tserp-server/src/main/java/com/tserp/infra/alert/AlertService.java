package com.tserp.infra.alert;

/**
 * 告警通道抽象。T5.5 消息中心接入后扩展站内信/钉钉等，当前落 ERROR 日志。
 *
 * @author tserp
 */
public interface AlertService {

    void alert(String title, String detail);
}
