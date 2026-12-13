package com.scf.ploi.demo.application.channel;

import com.scf.ploi.demo.api.dto.L601RequestDTO;
import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.CustomerInfo;
import com.scf.ploi.demo.domain.shared.DateRange;
import com.scf.ploi.demo.domain.shared.Money;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 前置层渠道适配器（三板斧第一斧）：把某一接入方的原始报文「归一」为标准保函三方开立申请报文。
 * <p>
 * 实现类在 infrastructure（infrastructure 依赖 application，见设计文档 §5.2）。
 * 新增渠道 = 新增一个实现并声明 {@link #channelCode()}，主流程零改动。
 * <p>
 * 职责约定（架构规范）：
 * <ul>
 *   <li><b>标准共享逻辑</b>：放在本接口内——{@link #normalize} 默认实现（标准字段直映）
 *       与静态辅助方法 {@link #readString} / {@link #parseAttachments}，所有渠道复用，禁止在各 adapter 内重复实现；</li>
 *   <li><b>渠道差异逻辑</b>：在各自 adapter 重写 {@link #normalize}，差异只关在实现类内，不泄漏到标准层；</li>
 *   <li><b>个性化逻辑</b>：走 {@link ChannelExtPoint} 扩展点（编排层），不进 adapter。</li>
 * </ul>
 */
public interface ChannelPreApplyAdapter {

    /** 归属渠道编码（注册表路由键）。 */
    String channelCode();

    /**
     * 核心方法：把接入方原始报文归一为标准保函三方开立申请报文。
     * <p>
     * 默认实现为「标准字段直映」——金额、日期、附件均为标准格式、字段名标准命名的渠道
     * （如 CHANNEL_A）无需重写，自动 fallback 到本默认逻辑；差异渠道重写即可。
     */
    default StandardPreApplyCommand normalize(L601RequestDTO raw) {
        return mapStandardFields(raw);
    }

    /**
     * 标准字段直映（默认逻辑的具体实现，static 以便差异渠道在归一后复用）。
     * 字段名约定：customerNo / customerName / amount / currency / startDate(yyyy-MM-dd) /
     * endDate / guaranteeType / signingElementNo / attachments([{fileName, fileUrl}])。
     */
    static StandardPreApplyCommand mapStandardFields(L601RequestDTO raw) {
        Map<String, Object> b = raw.getBody();
        return new StandardPreApplyCommand(raw.getChannelCode(), raw.getChannelBizNo(),
                new CustomerInfo(readString(b, "customerNo"), readString(b, "customerName")),
                Money.of(readString(b, "amount"), readString(b, "currency")),
                DateRange.of(LocalDate.parse(readString(b, "startDate")), LocalDate.parse(readString(b, "endDate"))),
                readString(b, "guaranteeType"), parseAttachments(b), readString(b, "signingElementNo"),
                new HashMap<>());
    }

    /** 通用读取：字段缺失返回 null（与各渠道既有行为一致，避免各 adapter 重复实现）。 */
    static String readString(Map<String, Object> b, String key) {
        Object v = b.get(key);
        return v == null ? null : String.valueOf(v);
    }

    /** 通用附件解析：标准附件为 [{fileName, fileUrl}] 对象列表。 */
    @SuppressWarnings("unchecked")
    static List<Attachment> parseAttachments(Map<String, Object> b) {
        List<Attachment> list = new ArrayList<>();
        Object v = b.get("attachments");
        if (v instanceof List) {
            for (Object item : (List<Object>) v) {
                if (item instanceof Map) {
                    Map<String, Object> m = (Map<String, Object>) item;
                    list.add(new Attachment(readString(m, "fileName"), readString(m, "fileUrl")));
                }
            }
        }
        return list;
    }
}
