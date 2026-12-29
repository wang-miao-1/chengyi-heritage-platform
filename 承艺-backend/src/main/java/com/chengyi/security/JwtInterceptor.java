package com.chengyi.security;

import com.chengyi.common.BizException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * JwtInterceptor —— 登录与角色校验
 * 规则：默认全部接口需登录，@PublicApi 放行，@RequireAdmin 额外校验管理员
 */
public class JwtInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;

    public JwtInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 非控制器方法（静态资源、错误页）直接放行
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        // 公开接口放行；但仍尝试解析令牌，便于后续按登录态返回差异化内容
        if (isPublic(handlerMethod)) {
            tryLoadUser(request);
            return true;
        }

        String token = resolveToken(request);
        if (JwtUtil.isInvalid(token)) {
            throw new BizException(401, "请先登录");
        }
        try {
            UserContext.set(jwtUtil.authenticate(token));
        } catch (Exception ex) {
            if (JwtUtil.isTokenError(ex)) {
                throw new BizException(401, "登录已过期，请重新登录");
            }
            throw ex;
        }

        if (requireAdmin(handlerMethod) && !"ADMIN".equals(UserContext.require().role())) {
            throw new BizException(403, "需要管理员权限");
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 线程复用，必须清理，避免身份串号
        UserContext.clear();
    }

    private boolean isPublic(HandlerMethod handlerMethod) {
        return handlerMethod.hasMethodAnnotation(PublicApi.class)
                || handlerMethod.getBeanType().isAnnotationPresent(PublicApi.class);
    }

    private boolean requireAdmin(HandlerMethod handlerMethod) {
        return handlerMethod.hasMethodAnnotation(RequireAdmin.class)
                || handlerMethod.getBeanType().isAnnotationPresent(RequireAdmin.class);
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7).trim();
        }
        return null;
    }

    private void tryLoadUser(HttpServletRequest request) {
        String token = resolveToken(request);
        if (JwtUtil.isInvalid(token)) {
            return;
        }
        try {
            UserContext.set(jwtUtil.authenticate(token));
        } catch (Exception ignored) {
            // 公开接口上的无效令牌不影响访问，静默忽略
        }
    }
}
