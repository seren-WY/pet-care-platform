package com.petcare.service;

import com.petcare.entity.ServiceOrder;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class CredentialLifecycleTest {
    private final LocalDateTime appointment = LocalDateTime.of(2030,1,2,12,0);

    private CredentialLifecycle.Window window(String state, int minutes, String stored, LocalDateTime checkout) {
        var order = new ServiceOrder();
        order.setAppointmentTime(appointment);
        order.setStatus(state);
        return CredentialLifecycle.resolve(order, appointment.plusMinutes(minutes), stored,
                appointment.minusMinutes(30), null, checkout, 20);
    }

    @Test
    void activationRequiresHandoverAndIncludesFirstMinute() {
        assertFalse(window("HANDOVER_DIFF",0,"ACTIVE",null).available());
        assertFalse(window("CREDENTIAL_ACTIVE",-31,"PENDING",null).available());
        assertTrue(window("CREDENTIAL_ACTIVE",-30,"PENDING",null).available());
        assertFalse(window("CANCELLED",0,"ACTIVE",null).available());
    }

    @Test
    void beforeStartUsesScheduledLimitButInProgressUsesActualService() {
        var last = window("CREDENTIAL_ACTIVE",49,"USED",null);
        assertTrue(last.available());
        assertEquals(appointment.plusMinutes(50), last.until());
        assertFalse(window("CREDENTIAL_ACTIVE",50,"USED",null).available());
        assertTrue(window("IN_SERVICE",70,"USED",null).available());
        assertFalse(window("L2_PROCESSING",10,"USED",null).available());
        assertFalse(window("IN_SERVICE",0,"EXPIRED",null).available());
    }

    @Test
    void checkoutWindowEndsExactlyThirtyMinutesLater() {
        var end = appointment.plusMinutes(52);
        assertTrue(window("REPORT_PENDING",81,"USED",end).available());
        assertFalse(window("COMPLETED",82,"USED",end).available());
    }
}
