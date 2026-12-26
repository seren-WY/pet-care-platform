package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.petcare.config.CurrentUser;
import com.petcare.dto.CancelApplyDTO;
import com.petcare.entity.*;
import com.petcare.mapper.CancelApplyMapper;
import com.petcare.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Set;
import static com.petcare.common.Rules.*;
import static com.petcare.enums.OrderStatus.*;

@Service
@RequiredArgsConstructor
public class CancelApplyServiceImpl implements CancelApplyService {
    private final CancelApplyMapper applications;
    private final OrderWorkflow workflow;
    private static final Set<String> ALLOWED = Set.of("ACCEPTED","PENDING_HANDOVER","HANDOVER_DIFF",
            "CREDENTIAL_ACTIVE","IN_SERVICE","L2_WAITING_CS","L3_SUSPENDED","L2_PROCESSING","L3_PROCESSING");

    @Transactional
    public CancelApply apply(CancelApplyDTO dto) {
        var order = workflow.lock(dto.getOrderId());
        CurrentUser.role(dto.getApplyRole());
        CurrentUser.self(dto.getApplyUserId());
        if ("PET_OWNER".equals(dto.getApplyRole())) CurrentUser.owner(order);
        else CurrentUser.sitter(order,dto.getApplyUserId());
        require(ALLOWED.contains(order.getStatus()), "该订单当前不能申请取消或退单");
        workflow.requireNoApplication(order.getId());
        var a = new CancelApply();
        a.setOrderId(order.getId());
        a.setApplyUserId(dto.getApplyUserId());
        a.setApplyRole(dto.getApplyRole());
        a.setReason(text(dto.getReason(),500,"取消或退单原因"));
        a.setStatus("PENDING");
        applications.insert(a);
        return a;
    }

    @Transactional
    public void audit(Long id, Boolean pass, String remark, boolean reassign) {
        CurrentUser.role("ADMIN");
        require(pass != null, "请选择审核结果");
        var ref = applications.selectById(id);
        require(ref != null, "申请不存在");
        var order = workflow.lock(ref.getOrderId());
        var a = applications.selectOne(new QueryWrapper<CancelApply>().eq("id",id).last("FOR UPDATE"));
        require("PENDING".equals(a.getStatus()), "该申请已处理");
        require(!reassign || (pass && "SITTER".equals(a.getApplyRole())), "仅通过宠托师退单时可重新派单");
        if (pass) {
            workflow.move(order,CANCELLED);
            if (reassign) workflow.reissue(order);
        }
        a.setStatus(pass ? "APPROVED" : "REJECTED");
        require(remark == null || remark.length() <= 500, "审核意见最多500字");
        a.setAuditRemark(remark);
        applications.updateById(a);
    }
}
