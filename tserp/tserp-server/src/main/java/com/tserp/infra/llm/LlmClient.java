package com.tserp.infra.llm;

/**
 * LLM 客户端抽象（02 文档：Claude/通义等，用于简介补全与平台差异化标题）。
 * provider 可配（tserp.llm.provider: mock/claude/qwen），V1 Mock；
 * 真实实现接入时注意 api-key 走环境变量，禁止明文入库（硬性约束5同级要求）。
 *
 * @author tserp
 */
public interface LlmClient {

    /**
     * 单轮对话补全
     *
     * @param system 系统提示词（角色设定）
     * @param user   用户提示词（任务与素材）
     * @return 生成文本
     */
    String chat(String system, String user);
}
