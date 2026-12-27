package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.petcare.config.CurrentUser;
import com.petcare.dto.OrderCreateDTO;
import com.petcare.entity.*;
import com.petcare.mapper.*;
import com.petcare.service.OrderService;
import com.petcare.service.OrderWorkflow;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import static com.petcare.common.Rules.*;
import static com.petcare.enums.OrderStatus.*;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {
    private final ServiceOrderMapper orders;
    private final HealthSnapshotMapper snapshots;
    private final AccessCredentialMapper credentials;
    private final PetMapper pets;
    private final ServiceTypeMapper types;
    private final UserMapper users;
    private final OrderWorkflow workflow;
    private final com.petcare.service.VisitTime time;
    private final com.petcare.service.CredentialLifecycle credentialsState;
    private final JdbcTemplate db;

    @Value("${petcare.dispatch-minutes:30}")
    private long dispatchMinutes;

    @Override
    @Transactional
    public ServiceOrder create(OrderCreateDTO dto) {
        CurrentUser.role("PET_OWNER");
        CurrentUser.self(dto.getOwnerId());
        require(Integer.valueOf(1).equals(CurrentUser.get().getRealNameStatus()), "请先完成实名认证");
        Pet pet = pets.selectOne(new QueryWrapper<Pet>().eq("id",dto.getPetId()).last("FOR UPDATE"));
        require(pet != null && pet.getOwnerId().equals(dto.getOwnerId()), "请选择自己的宠物");
        ServiceType type = types.selectById(dto.getServiceTypeId());
        require(type != null, "服务类型不存在");
        require(!type.getName().contains("遛") || "DOG".equals(pet.getType()), "代遛服务请选择狗狗");
        require(dto.getAppointmentTime() != null && dto.getAppointmentTime().isAfter(LocalDateTime.now()), "请选择未来的上门时间");
        require("PASSWORD".equals(dto.getAccessMethod()) || "KEY".equals(dto.getAccessMethod()), "入户方式无效");
        BigDecimal amount = dto.getAmount();
        require(amount != null && amount.scale() <= 2 && amount.compareTo(BigDecimal.valueOf(30)) >= 0
                && amount.compareTo(BigDecimal.valueOf(80)) <= 0 && amount.remainder(BigDecimal.TEN).signum() == 0,
                "请选择 30、40、50、60、70 或 80 元的预约金额");
        ServiceOrder o = new ServiceOrder();
        o.setOwnerId(dto.getOwnerId());
        o.setServiceTypeId(dto.getServiceTypeId());
        o.setPetId(dto.getPetId());
        o.setAppointmentTime(dto.getAppointmentTime());
        o.setAccessMethod(dto.getAccessMethod());
        o.setAmount(dto.getAmount());
        o.setStatus(PENDING_ACCEPT.name());
        o.setSettleStatus(0);
        orders.insert(o);

        HealthSnapshot h = new HealthSnapshot();
        h.setOrderId(o.getId());
        h.setPetId(o.getPetId());
        h.setMentalState(text(dto.getMentalState(),50,"精神状态"));
        h.setSkinWound(text(dto.getSkinWound(),255,"皮肤外伤情况"));
        h.setVomitDiarrhea(text(dto.getVomitDiarrhea(),255,"呕吐或腹泻情况"));
        h.setMedicationRecord(text(dto.getMedicationRecord(),255,"用药记录"));
        snapshots.insert(h);
        if ("PASSWORD".equals(o.getAccessMethod())) {
            AccessCredential ac = new AccessCredential();
            ac.setOrderId(o.getId());
            ac.setCredentialStr(UUID.randomUUID().toString().substring(0,8));
            ac.setStatus("PENDING");
            ac.setEffectiveTime(o.getAppointmentTime().minusMinutes(30));
            credentials.insert(ac);
        }
        return o;
    }

    private LocalDateTime deadline(ServiceOrder o) {
        return o.getCreateTime().plusMinutes(Math.max(0,dispatchMinutes));
    }

    private List<ServiceOrder> decorate(List<ServiceOrder> list) {
        if (list.isEmpty()) return list;
        var ids = list.stream().map(ServiceOrder::getId).toList();
        var byPet = new HashMap<Long,Pet>();
        pets.selectByIds(list.stream().map(ServiceOrder::getPetId).distinct().toList())
            .forEach(p -> byPet.put(p.getId(),p));
        var byId = new HashMap<Long,ServiceOrder>();
        for (ServiceOrder o : list) {
            o.setPet(byPet.get(o.getPetId()));
            if (PENDING_ACCEPT.name().equals(o.getStatus())) o.setAcceptDeadline(deadline(o));
            byId.put(o.getId(),o);
        }
        String placeholders = String.join(",",Collections.nCopies(ids.size(),"?"));
        db.query("SELECT r.order_id,c.score FROM service_report r JOIN service_check_record c ON c.report_id=r.id WHERE r.order_id IN (" + placeholders + ")",
                rs -> { byId.get(rs.getLong(1)).setTrustScore(rs.getInt(2)); }, ids.toArray());
        db.query("SELECT order_id FROM cancel_apply WHERE status='PENDING' AND order_id IN (" + placeholders + ")",
                rs -> { byId.get(rs.getLong(1)).setCancelPending(true); }, ids.toArray());
        db.query("SELECT r.original_id,r.replacement_id,o.sitter_id FROM order_reissue r JOIN service_order o ON o.id=r.original_id WHERE r.replacement_id IN (" + placeholders + ")",
                rs -> {
                    var replacement=byId.get(rs.getLong(2));
                    replacement.setOriginalOrderId(rs.getLong(1));
                    if ("ADMIN".equals(CurrentUser.get().getRole())) replacement.setPreviousSitterId(rs.getLong(3));
                    if ("PENDING_ACCEPT".equals(replacement.getStatus())) replacement.setAcceptDeadline(replacement.getCreateTime());
                },ids.toArray());
        return list;
    }
    @Override
    public ServiceOrder getById(Long id) {
        ServiceOrder o = orders.selectById(id);
        require(o != null, "订单不存在");
        boolean hall = "SITTER".equals(CurrentUser.get().getRole()) && PENDING_ACCEPT.name().equals(o.getStatus());
        if (!hall) CurrentUser.participant(o);
        decorate(List.of(o));
        o.setServerTime(LocalDateTime.now().withNano(0));
        if (hall) return o;
        var replacements = db.queryForList("SELECT replacement_id FROM order_reissue WHERE original_id=?",Long.class,id);
        if (!replacements.isEmpty()) o.setReplacementOrderId(replacements.get(0));
        if ("IN_SERVICE".equals(o.getStatus())) o.setActiveSeconds(time.activeSeconds(id));
        if ("PASSWORD".equals(o.getAccessMethod())) {
            var window = credentialsState.window(o, o.getServerTime());
            o.setCredentialStatus(window.status());
            o.setCredentialFrom(window.from());
            o.setCredentialUntil(window.until());
        }
        o.setHealthSnapshot(snapshots.selectOne(new QueryWrapper<HealthSnapshot>().eq("order_id",id)));
        var handover = db.queryForList("""
            SELECT check_result AS checkResult,diff_description AS diffDescription,photo AS photoUrl,
            checked_at AS checkedAt,confirmed_at AS confirmedAt FROM handover_check WHERE order_id=?
            """,id);
        if (!handover.isEmpty()) o.setHandover(handover.get(0));
        o.setEvents(db.queryForList("""
            SELECT level,description,status,handle_result AS handleResult FROM exception_report WHERE order_id=? ORDER BY id DESC
            """,id));
        if ("ADMIN".equals(CurrentUser.get().getRole())) {
            o.setCredentialViews(db.queryForList("""
                SELECT sitter_id AS sitterId,viewed_at AS viewedAt FROM credential_view_log
                WHERE order_id=? ORDER BY id DESC
                """,id));
        }
        o.setApplications(db.queryForList("""
            SELECT apply_role AS applyRole,reason,status,audit_remark AS auditRemark FROM cancel_apply WHERE order_id=? ORDER BY id DESC
            """, id));
        return o;
    }
    @Override
    public List<ServiceOrder> listAll() {
        var q = new QueryWrapper<ServiceOrder>();
        if ("SITTER".equals(CurrentUser.get().getRole())) {
            Long sitter = CurrentUser.get().getId();
            q.and(w -> w.eq("status","PENDING_ACCEPT").apply("""
                NOT EXISTS (SELECT 1 FROM order_reissue r JOIN service_order o ON o.id=r.original_id
                    WHERE r.replacement_id=service_order.id AND o.sitter_id={0})
                """,sitter).or().eq("sitter_id",sitter));
        } else CurrentUser.role("ADMIN");
        return decorate(orders.selectList(q.orderByDesc("id")));
    }
    @Override
    public List<ServiceOrder> listByOwner(Long ownerId) {
        CurrentUser.role("PET_OWNER");
        CurrentUser.self(ownerId);
        return decorate(orders.selectList(new QueryWrapper<ServiceOrder>().eq("owner_id",ownerId).orderByDesc("id")));
    }
    @Override
    public List<ServiceOrder> lowScore() {
        CurrentUser.role("ADMIN");
        return decorate(orders.selectList(new QueryWrapper<ServiceOrder>().inSql("id",
                "SELECT r.order_id FROM service_report r JOIN service_check_record c ON c.report_id=r.id WHERE c.low_score_flag=1").orderByDesc("id")));
    }
    @Override
    @Transactional
    public void accept(Long orderId, Long sitterId) {
        ServiceOrder o = workflow.lock(orderId);
        var previous = db.queryForList("""
                SELECT o.sitter_id FROM order_reissue r JOIN service_order o ON r.original_id=o.id
                WHERE r.replacement_id=?
                """, Long.class,orderId);
        require(!previous.contains(sitterId),"请为重新派发的订单选择其他宠托师");
        if ("ADMIN".equals(CurrentUser.get().getRole())) {
            require(!previous.isEmpty() || !LocalDateTime.now().isBefore(deadline(o)), "订单尚未超时，请等待宠托师接单");
        } else {
            CurrentUser.role("SITTER");
            CurrentUser.self(sitterId);
        }
        require(OrderWorkflow.eligible(users.selectById(sitterId)), "宠托师需完成实名并通过资质审核");
        o.setSitterId(sitterId);
        workflow.move(o, ACCEPTED);
    }
    @Override
    @Transactional
    public void cancelFree(Long orderId) {
        ServiceOrder o = workflow.lock(orderId);
        CurrentUser.owner(o);
        require(PENDING_ACCEPT.name().equals(o.getStatus()), "只有待接单可自由取消");
        workflow.move(o, CANCELLED);
    }
}
