package com.petcare.service;

import com.petcare.dto.CancelApplyDTO;
import com.petcare.entity.CancelApply;

public interface CancelApplyService {
    CancelApply apply(CancelApplyDTO dto);
    void audit(Long applyId, Boolean pass, String remark, boolean reassign);
}
