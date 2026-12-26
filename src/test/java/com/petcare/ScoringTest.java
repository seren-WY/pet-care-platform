package com.petcare;

import com.petcare.common.BizException;
import com.petcare.common.OrderStateMachine;
import com.petcare.service.Scoring;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static com.petcare.enums.OrderStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class ScoringTest {
    private final LocalDateTime scheduled = LocalDateTime.of(2030,1,1,12,0);

    @Test
    void requiresEveryTaskForTheSelectedService() {
        String feed = "{\"feed\":true,\"water\":true,\"litter\":true,\"window\":true}";
        assertTrue(Scoring.allChecked(feed,false));
        assertFalse(Scoring.allChecked(feed,true));
        assertFalse(Scoring.allChecked("{\"feed\":true}",false));
        assertFalse(Scoring.allChecked(feed.replace("true","\"true\""),false));
        assertThrows(BizException.class, () -> Scoring.allChecked("not-json",false));
        assertTrue(Scoring.allChecked("""
            {"leash":true,"outdoor":true,"litter":true,"water":true,"window":true}
            """,true));
    }

    @Test
    void scoresWindowPhotosAndMinimumDurationSeparately() {
        var c = Scoring.score(3,scheduled,scheduled.minusMinutes(30),scheduled,scheduled.plusMinutes(50),20,20,true);
        assertEquals(100,c.getScore());
        var shortWalk = Scoring.score(3,scheduled,scheduled,scheduled,scheduled,29,30,true);
        assertEquals(75,shortWalk.getScore());
        var late = Scoring.score(2,scheduled,scheduled,scheduled,scheduled.plusMinutes(61),30,30,true);
        assertEquals(50,late.getScore());
        assertEquals(1,late.getLowScoreFlag());
    }

    @Test
    void blocksSkippingConfirmationAndResumingClosedOrders() {
        assertThrows(BizException.class, () -> OrderStateMachine.check(HANDOVER_DIFF,IN_SERVICE));
        assertThrows(BizException.class, () -> OrderStateMachine.check(REPORT_DISPUTED,COMPLETED));
        assertThrows(BizException.class, () -> OrderStateMachine.check(CANCELLED,ACCEPTED));
        assertDoesNotThrow(() -> OrderStateMachine.check(HANDOVER_DIFF,CREDENTIAL_ACTIVE));
        assertDoesNotThrow(() -> OrderStateMachine.check(REPORT_DISPUTED,REPORT_PENDING));
    }
}
