package com.petcare.service;

import com.petcare.common.BizException;
import com.petcare.config.CurrentUser;
import com.petcare.entity.ServiceOrder;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.*;
import static com.petcare.common.Rules.require;

@Service
@RequiredArgsConstructor
public class Evidence {
    private final OrderWorkflow workflow;
    private final JdbcTemplate db;

    private String image(byte[] bytes) {
        require(bytes.length >= 16 && bytes.length <= 6*1024*1024, "每张照片需小于 6 MB");
        String format;
        if (bytes[0]==(byte)0xff && bytes[1]==(byte)0xd8 && bytes[2]==(byte)0xff) format = "jpeg";
        else if (bytes[0]==(byte)0x89 && bytes[1]=='P' && bytes[2]=='N' && bytes[3]=='G') format = "png";
        else if (bytes[0]=='R' && bytes[1]=='I' && bytes[2]=='F' && bytes[3]=='F'
                && bytes[8]=='W' && bytes[9]=='E' && bytes[10]=='B' && bytes[11]=='P') format = "webp";
        else throw new BizException("请上传 JPG、PNG 或 WebP 格式照片");
        return "data:image/"+format+";base64,"+Base64.getEncoder().encodeToString(bytes);
    }

    public String handover(String input) {
        require(input != null && input.startsWith("data:image/") && input.contains(";base64,")
                && input.length() < 8500000, "请上传核验照片，单张不超过 6 MB");
        try {
            return image(Base64.getDecoder().decode(input.substring(input.indexOf(',')+1)));
        } catch (IllegalArgumentException e) {
            throw new BizException("核验照片格式无效");
        }
    }
    @Transactional(rollbackFor=Exception.class)
    public void save(Long orderId, Long sitterId, List<MultipartFile> files) throws IOException {
        ServiceOrder o = workflow.lock(orderId);
        CurrentUser.sitter(o,sitterId);
        require("IN_SERVICE".equals(o.getStatus()),"仅服务中可以上传照片");
        require(!files.isEmpty() && files.size() <= 12,"请选择 1 至 12 张服务照片");
        db.update("DELETE FROM service_photo WHERE order_id=?",orderId);
        int seq = 0;
        for (MultipartFile file : files) {
            db.update("INSERT INTO service_photo(order_id,seq,photo) VALUES(?,?,?)",orderId,++seq,image(file.getBytes()));
        }
    }

    public List<String> photos(Long id) {
        return db.queryForList("SELECT photo FROM service_photo WHERE order_id=? ORDER BY seq",String.class,id);
    }
}
