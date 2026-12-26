package com.petcare.config;

import com.petcare.entity.User;
import com.petcare.entity.ServiceOrder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import static com.petcare.common.Rules.require;

public final class CurrentUser {
    private CurrentUser() {}
    static final String KEY = CurrentUser.class.getName();

    public static User get() {
        var ctx = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
        User user = (User) ctx.getRequest().getAttribute(KEY);
        require(user != null, "请重新登录");
        return user;
    }
    public static void role(String role) {
        require(get().getRole().equals(role), "当前身份无权执行此操作");
    }
    public static void self(Long id) {
        require(get().getId().equals(id), "账号与当前登录用户不一致");
    }
    public static void sitter(ServiceOrder order, Long sitterId) {
        role("SITTER");
        self(sitterId);
        require(sitterId.equals(order.getSitterId()), "仅接单宠托师可操作");
    }
    public static void owner(ServiceOrder order) {
        role("PET_OWNER");
        self(order.getOwnerId());
    }
    public static void participant(ServiceOrder o) {
        switch (get().getRole()) {
            case "ADMIN" -> {}
            case "SITTER" -> self(o.getSitterId());
            default -> owner(o);
        }
    }
}
