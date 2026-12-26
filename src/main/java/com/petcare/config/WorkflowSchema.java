package com.petcare.config;

import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;

@Component
public class WorkflowSchema {
    public WorkflowSchema(DataSource source) {
        // 已部署的库无需给运行账号授予建表权限。
        Integer installed = new JdbcTemplate(source).queryForObject("""
            SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
            AND table_name IN ('handover_check','service_photo','credential_view_log','exception_resolution','report_confirmation',
                'exception_intervention','order_reissue','order_notice')
            """, Integer.class);
        if (Integer.valueOf(8).equals(installed)) return;
        var setup = new ResourceDatabasePopulator(new ClassPathResource("workflow.sql"));
        setup.setSqlScriptEncoding("UTF-8");
        setup.execute(source);
    }
}
