package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.config.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notices")
@RequiredArgsConstructor
public class NoticeController {
    private final JdbcTemplate db;

    @GetMapping
    public Result<?> unread() {
        return Result.success(db.queryForList("""
                SELECT n.id,n.order_id AS orderId,n.kind,n.created_at AS createdAt,
                       CASE WHEN n.kind='L3' AND o.status NOT IN ('L3_SUSPENDED','L3_PROCESSING')
                            THEN '紧急异常已处理，请查看处理记录' ELSE n.message END AS message,
                       CASE WHEN n.kind='L3' AND o.status IN ('L3_SUSPENDED','L3_PROCESSING')
                            THEN 1 ELSE 0 END AS urgent
                FROM order_notice n JOIN service_order o ON n.order_id=o.id
                WHERE n.user_id=? AND n.read_at IS NULL
                ORDER BY urgent DESC,n.id DESC
                """, CurrentUser.get().getId()));
    }

    @PostMapping("/{id}/read")
    public Result<Void> read(@PathVariable Long id) {
        db.update("UPDATE order_notice SET read_at=NOW() WHERE id=? AND user_id=? AND read_at IS NULL",
                id,CurrentUser.get().getId());
        return Result.success();
    }
}
