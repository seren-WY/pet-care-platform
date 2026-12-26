-- Additive upgrade for installations already initialized from the root schema.sql.
CREATE TABLE IF NOT EXISTS handover_check (
    order_id BIGINT PRIMARY KEY, sitter_id BIGINT NOT NULL,
    check_result VARCHAR(12) NOT NULL, diff_description VARCHAR(500),
    photo MEDIUMTEXT NOT NULL, checked_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    confirmed_at DATETIME
);
CREATE TABLE IF NOT EXISTS service_photo (
    order_id BIGINT NOT NULL, seq INT NOT NULL, photo MEDIUMTEXT NOT NULL,
    uploaded_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY(order_id,seq)
);
CREATE TABLE IF NOT EXISTS credential_view_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, sitter_id BIGINT NOT NULL,
    viewed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, INDEX(order_id)
);
CREATE TABLE IF NOT EXISTS exception_resolution (
    exception_id BIGINT PRIMARY KEY, admin_id BIGINT NOT NULL, resolved_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS report_confirmation (
    order_id BIGINT PRIMARY KEY, remark VARCHAR(500), confirmed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
INSERT INTO sitter_tag(tag_name)
SELECT choices.tag FROM (
    SELECT '擅长猫咪' tag UNION ALL SELECT '擅长大型犬' UNION ALL SELECT '照料胆小宠物'
    UNION ALL SELECT '老年宠物' UNION ALL SELECT '喂药护理'
) choices WHERE NOT EXISTS(SELECT 1 FROM sitter_tag t WHERE t.tag_name=choices.tag);

CREATE TABLE IF NOT EXISTS exception_intervention (
    exception_id BIGINT PRIMARY KEY, admin_id BIGINT NOT NULL,
    started_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS order_reissue (
    original_id BIGINT PRIMARY KEY, replacement_id BIGINT NOT NULL UNIQUE
);
CREATE TABLE IF NOT EXISTS order_notice (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, order_id BIGINT NOT NULL,
    kind VARCHAR(24) NOT NULL, message VARCHAR(120) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, read_at DATETIME,
    INDEX user_unread (user_id, read_at, id)
);
