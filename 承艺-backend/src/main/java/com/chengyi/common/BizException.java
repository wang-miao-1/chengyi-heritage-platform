package com.chengyi.common;

/**
 * BizException —— 业务异常
 * 约定：code 复用 HTTP 语义（400 参数错误、401 未登录、403 无权限、404 不存在、409 冲突）
 */
public class BizException extends RuntimeException {

    private final int code;

    public BizException(String message) {
        this(400, message);
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
