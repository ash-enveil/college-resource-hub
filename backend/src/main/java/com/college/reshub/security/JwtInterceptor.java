package com.college.reshub.security;

import com.college.reshub.common.ApiResult;
import com.college.reshub.common.BizException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

/**
 * 登录态与角色校验：解析 Bearer Token 写入 UserContext，并按 @RequireRole 拦截越权请求。
 */
@Component
@RequiredArgsConstructor
public class JwtInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String AUTHORIZATION = "Authorization";

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod()) || !(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        String token = bearerToken(request);
        if (token == null) {
            return reject(response, 401, "未登录或登录已过期");
        }

        LoginUser user;
        try {
            user = jwtUtil.parse(token);
        } catch (BizException e) {
            return reject(response, e.getCode(), e.getMessage());
        }
        UserContext.set(user);

        RequireRole require = requireRole(handlerMethod);
        if (require != null && !hasAnyRole(require.value(), user.role())) {
            return reject(response, 403, "当前角色无此操作权限");
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }

    /** 方法上的注解优先于类上的注解 */
    private RequireRole requireRole(HandlerMethod handlerMethod) {
        RequireRole require = handlerMethod.getMethodAnnotation(RequireRole.class);
        return require != null ? require : handlerMethod.getBeanType().getAnnotation(RequireRole.class);
    }

    private boolean hasAnyRole(String[] allowed, String actualRole) {
        return Arrays.stream(allowed).anyMatch(role -> role.equalsIgnoreCase(actualRole));
    }

    private String bearerToken(HttpServletRequest request) {
        String header = request.getHeader(AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }
        return header.substring(BEARER_PREFIX.length());
    }

    private boolean reject(HttpServletResponse response, int code, String message) throws Exception {
        response.setStatus(code == 401 ? 401 : 403);
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(ApiResult.fail(code, message)));
        return false;
    }
}
