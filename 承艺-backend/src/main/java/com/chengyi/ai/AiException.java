package com.chengyi.ai;

/**
 * AiException —— 模型调用异常
 * 区分“配置缺失”与“调用失败”，便于任务记录不同错误文案
 */
public class AiException extends RuntimeException {

    public AiException(String message) {
        super(message);
    }

    public AiException(String message, Throwable cause) {
        super(message, cause);
    }
}
