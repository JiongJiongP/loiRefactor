package com.scf.ploi.demo.application.channel;

import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 扩展点注册表：按渠道取扩展点，无注册渠道返回 NOOP（默认空实现）。
 */
@Component
public class ChannelExtPointRegistry {

    private static final ChannelExtPoint NOOP = new ChannelExtPoint() {
        @Override
        public String channelCode() {
            return "NOOP";
        }

        @Override
        public void beforeSave(StandardPreApplyContext ctx) {
        }

        @Override
        public void afterCreated(PreApplicationDO preApply) {
        }
    };

    private final Map<String, ChannelExtPoint> points;

    public ChannelExtPointRegistry(List<ChannelExtPoint> pointList) {
        Map<String, ChannelExtPoint> map = new HashMap<>();
        for (ChannelExtPoint p : pointList) {
            map.put(p.channelCode(), p);
        }
        this.points = map;
    }

    public ChannelExtPoint get(String channelCode) {
        return points.getOrDefault(channelCode, NOOP);
    }
}
