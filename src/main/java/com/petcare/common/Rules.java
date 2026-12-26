package com.petcare.common;

public final class Rules {
    private Rules() {}
    public static void require(boolean ok, String message) {
        if (!ok) throw new BizException(message);
    }
    public static String text(String value, int max, String field) {
        require(value != null && !value.isBlank(), "请填写" + field);
        require(value.trim().length() <= max, field + "不能超过" + max + "字");
        return value.trim();
    }
}
