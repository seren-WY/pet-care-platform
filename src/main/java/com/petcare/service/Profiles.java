package com.petcare.service;

import com.petcare.config.CurrentUser;
import com.petcare.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static com.petcare.common.Rules.require;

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
        db.update("DELETE FROM sitter_tag_rel WHERE sitter_id=?", user.getId());
        for (String tag : new LinkedHashSet<>(tags)) {
            int added = db.update("""
                INSERT INTO sitter_tag_rel(sitter_id,tag_id)
                SELECT ?, MIN(id) FROM sitter_tag WHERE tag_name=? HAVING COUNT(*)>0
                """, user.getId(), tag);
            require(added == 1, "请选择有效的擅长标签");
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
