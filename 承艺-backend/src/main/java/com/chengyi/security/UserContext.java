package com.chengyi.security;

import com.chengyi.common.BizException;

/**
 * UserContext —— 请求级用户上下文
 * 由 JwtInterceptor 在 preHandle 写入、afterCompletion 清理，业务层直接读取
 */
public final class UserContext {

    private static final ThreadLocal<CurrentUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(CurrentUser user) {
        HOLDER.set(user);
    }

    public static CurrentUser get() {
        return HOLDER.get();
    }

    /** 取当前用户，未登录时抛 401，供需要登录的业务直接调用 */
    public static CurrentUser require() {
        CurrentUser user = HOLDER.get();
        if (user == null) {
            throw new BizException(401, "请先登录");
        }
        return user;
    }

    public static void clear() {
        HOLDER.remove();
    }
}
