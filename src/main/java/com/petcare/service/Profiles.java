package com.petcare.service;

import com.petcare.config.CurrentUser;
import com.petcare.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static com.petcare.common.Rules.require;
import static com.petcare.common.Rules.text;

@Service
@RequiredArgsConstructor
public class Profiles {
    private final JdbcTemplate db;

    public User enrich(User user) {
        if ("SITTER".equals(user.getRole())) {
            user.setTags(db.queryForList("""
                SELECT t.tag_name FROM sitter_tag_rel r JOIN sitter_tag t ON t.id=r.tag_id
                WHERE r.sitter_id=? ORDER BY t.id
                """, String.class, user.getId()));
            user.setAvgScore(db.queryForObject("""
                SELECT ROUND(AVG(c.score),1) FROM service_check_record c
                JOIN service_report r ON r.id=c.report_id JOIN service_order o ON o.id=r.order_id
                WHERE o.sitter_id=?
                """, Double.class, user.getId()));
        }
        return user;
    }

    @Transactional
    public void tags(List<String> tags) {
        CurrentUser.role("SITTER");
        User user = CurrentUser.get();
        require(Integer.valueOf(1).equals(user.getRealNameStatus()), "请先完成实名认证");
        db.queryForObject("SELECT id FROM `user` WHERE id=? FOR UPDATE", Long.class, user.getId());
        require(tags != null, "请提交擅长标签");
        Set<String> names = new LinkedHashSet<>();
        for (String tag : tags) names.add(text(tag, 20, "擅长标签"));
        require(names.size() <= 10, "最多选择 10 个擅长标签");
        db.update("DELETE FROM sitter_tag_rel WHERE sitter_id=?", user.getId());
        if (names.isEmpty()) return;
        // 旧库标签名没有唯一索引，用首个预设标签串行化词条的查找和创建。
        db.queryForList("SELECT id FROM sitter_tag ORDER BY id LIMIT 1 FOR UPDATE");
        Set<Long> ids = new LinkedHashSet<>();
        for (String name : names) {
            var matches = db.queryForList("""
                SELECT id FROM sitter_tag WHERE tag_name=? ORDER BY id LIMIT 1 FOR UPDATE
                """, Long.class, name);
            if (matches.isEmpty()) {
                db.update("INSERT INTO sitter_tag(tag_name) VALUES (?)", name);
                ids.add(db.queryForObject("SELECT LAST_INSERT_ID()", Long.class));
            } else {
                ids.add(matches.get(0));
            }
        }
        for (Long id : ids) {
            db.update("INSERT INTO sitter_tag_rel(sitter_id,tag_id) VALUES (?,?)", user.getId(), id);
        }
    }

    public List<Map<String,Object>> candidates(boolean approved) {
        CurrentUser.role("ADMIN");
        return db.queryForList("""
            SELECT id,username,role,real_name_status AS realNameStatus,audit_status AS auditStatus
            FROM `user` WHERE role IN ('SITTER','PET_OWNER')
            """ + (approved ? " AND role='SITTER' AND audit_status=1 AND real_name_status=1" : "")
            + " ORDER BY audit_status,real_name_status DESC,id DESC");
    }
}
