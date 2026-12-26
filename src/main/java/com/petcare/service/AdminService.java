package com.petcare.service;

import com.petcare.entity.*;
import java.util.List;

public interface AdminService {
    List<ServiceOrder> listLowScoreOrders();
    List<ExceptionReport> listExceptions();
    List<CancelApply> listCancelApplies();
    void auditCancel(Long applyId, Boolean pass, String remark, boolean reassign);
    void auditUser(Long userId, Integer auditStatus);
}
