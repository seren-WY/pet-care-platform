package com.petcare.config;

import com.petcare.entity.User;
import com.petcare.mapper.UserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class LoginSessions implements HandlerInterceptor {
    private final UserMapper users;
    private record Session(Long userId, Instant expires) {}
    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();

    public String open(Long userId) {
        Instant now = Instant.now();
        sessions.values().removeIf(s -> !s.expires().isAfter(now));
        String token = UUID.randomUUID().toString();
        sessions.put("Bearer " + token, new Session(userId, now.plus(12, ChronoUnit.HOURS)));
        return token;
    }
    public void close(String authorization) {
        if (authorization != null) sessions.remove(authorization);
    }
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equals(request.getMethod())) return true;
        String header = request.getHeader("Authorization");
        Session session = header == null ? null : sessions.get(header);
        if (session != null && session.expires().isAfter(Instant.now())) {
            User user = users.selectById(session.userId());
            if (user != null) {
                request.setAttribute(CurrentUser.KEY, user);
                return true;
            }
        }
        response.setStatus(401);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":401,\"msg\":\"登录已失效，请重新登录\",\"data\":null}");
        return false;
    }
}
