package com.petcare.service;

import com.petcare.common.BizException;
import com.petcare.entity.ServiceCheckRecord;
import tools.jackson.databind.json.JsonMapper;
import java.time.LocalDateTime;
import java.util.List;
import static com.petcare.common.Rules.require;

public final class Scoring {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private Scoring() {}

    public static boolean allChecked(String checklist, boolean walking) {
        try {
            var root = JSON.readTree(checklist);
            require(root != null && root.isObject(), "必检项格式错误");
            List<String> fields = walking ? List.of("leash","outdoor","water","litter","window")
                                          : List.of("feed","water","litter","window");
            return fields.stream().allMatch(k -> root.path(k).isBoolean() && root.path(k).asBoolean());
        } catch (tools.jackson.core.JacksonException | IllegalArgumentException e) {
            throw new BizException("必检项格式错误");
        }
    }

    public static ServiceCheckRecord score(int photos, LocalDateTime appointment, LocalDateTime checkin,
            LocalDateTime firstPhoto, LocalDateTime lastPhoto, int duration, int minimum, boolean allChecked) {
        var start = appointment.minusMinutes(30);
        var end = appointment.plusMinutes(minimum+30);
        boolean onTime = checkin != null && firstPhoto != null && lastPhoto != null
                && !checkin.isBefore(start) && !checkin.isAfter(appointment.plusMinutes(30))
                && !firstPhoto.isBefore(start) && !lastPhoto.isAfter(end);
        ServiceCheckRecord c = new ServiceCheckRecord();
        c.setPhotoPass(photos >= 3 ? 1 : 0);
        c.setTimePass(onTime ? 1 : 0);
        c.setDurationPass(duration >= minimum ? 1 : 0);
        c.setChecklistPass(allChecked ? 1 : 0);
        c.setScore(25 * (c.getPhotoPass()+c.getTimePass()+c.getDurationPass()+c.getChecklistPass()));
        c.setLowScoreFlag(c.getScore() < 60 ? 1 : 0);
        return c;
    }
}
