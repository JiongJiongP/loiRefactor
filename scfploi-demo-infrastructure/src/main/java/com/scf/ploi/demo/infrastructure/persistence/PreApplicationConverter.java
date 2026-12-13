package com.scf.ploi.demo.infrastructure.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.scf.ploi.demo.domain.preapply.model.PreApplicationDO;
import com.scf.ploi.demo.domain.shared.Attachment;
import com.scf.ploi.demo.domain.shared.BusinessException;
import com.scf.ploi.demo.domain.shared.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** 在预申请聚合与数据库记录之间转换，兼容历史附件的存储格式。 */
@Component
public class PreApplicationConverter {

    /** 新记录使用带前缀的 JSON，读取时可区分历史的名称和地址串。 */
    private static final String ATTACHMENTS_JSON_PREFIX = "json:";

    private final ObjectMapper objectMapper;

    /** 使用应用统一配置的 JSON 编解码器读写附件清单。 */
    public PreApplicationConverter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** 将聚合转换为 PO，统一保存接入方申请时间和附件。 */
    PreApplicationPO toPo(PreApplicationDO p) {
        PreApplicationPO po = new PreApplicationPO();
        po.setId(p.getId().getValue());
        po.setChannelCode(p.getChannelCode());
        po.setChannelBizNo(p.getChannelBizNo());
        po.setApplicationTime(p.getApplicationTime());
        po.setCustomerNo(p.getCustomer().getCustomerNo());
        po.setCustomerName(p.getCustomer().getCustomerName());
        po.setAmount(p.getAmount().getAmount());
        po.setCurrency(p.getAmount().getCurrency());
        po.setStartDate(p.getPeriod().getStart());
        po.setEndDate(p.getPeriod().getEnd());
        po.setGuaranteeType(p.getGuaranteeType());
        po.setAttachments(writeAttachments(p.getAttachments()));
        po.setSigningElementNo(p.getSigningElementNo());
        po.setStatus(p.getStatus().name());
        po.setUsedByApplyNo(p.getUsedByApplyNo());
        po.setReviewReason(p.getReviewReason());
        return po;
    }

    /** 从 PO 恢复聚合，历史记录可没有申请时间。 */
    PreApplicationDO toDomain(PreApplicationPO po) {
        return PreApplicationDO.rehydrate(po.getId(),
                po.getChannelCode(), po.getChannelBizNo(), po.getCustomerNo(), po.getCustomerName(),
                po.getAmount().toPlainString(), po.getCurrency(), po.getStartDate(), po.getEndDate(),
                po.getGuaranteeType(), readAttachments(po.getAttachments()), po.getSigningElementNo(), po.getStatus(),
                po.getUsedByApplyNo(), po.getReviewReason(), po.getApplicationTime());
    }

    /** 用 JSON 保留文件字段中的逗号和竖线，并在写入前检查列长度。 */
    private String writeAttachments(List<Attachment> attachments) {
        ArrayNode files = objectMapper.createArrayNode();
        for (Attachment attachment : attachments) {
            ObjectNode file = files.addObject();
            if (attachment.getFileId() != null) {
                file.put("fileId", attachment.getFileId());
                file.put("downloadVerificationCode", attachment.getDownloadVerificationCode());
            } else {
                file.put("fileName", attachment.getFileName());
                file.put("fileUrl", attachment.getFileUrl());
            }
        }
        String serialized = ATTACHMENTS_JSON_PREFIX + files;
        if (serialized.length() > 2000) {
            throw new BusinessException(ErrorCode.INVALID_PARAM, "附件清单序列化超过 2000 字符");
        }
        return serialized;
    }

    /** 读取带前缀的 JSON 或历史名称和地址串，旧记录无需重写即可使用。 */
    private List<Attachment> readAttachments(String serialized) {
        if (serialized == null || serialized.isEmpty()) {
            return Collections.emptyList();
        }
        if (!serialized.startsWith(ATTACHMENTS_JSON_PREFIX + "[")) {
            return Arrays.stream(serialized.split(","))
                    .map(item -> item.split("\\|", 2))
                    .map(parts -> new Attachment(parts[0], parts.length > 1 ? parts[1] : ""))
                    .collect(Collectors.toList());
        }

        List<Attachment> attachments = new ArrayList<>();
        try {
            for (JsonNode file : objectMapper.readTree(serialized.substring(ATTACHMENTS_JSON_PREFIX.length()))) {
                if (file.hasNonNull("fileId")) {
                    attachments.add(Attachment.fileReference(file.path("fileId").asText(),
                            file.path("downloadVerificationCode").asText()));
                } else {
                    attachments.add(new Attachment(file.path("fileName").asText(null),
                            file.path("fileUrl").asText(null)));
                }
            }
        } catch (JsonProcessingException e) {
            // 解析错误只描述存储格式，避免异常信息包含文件下载校验码。
            throw new IllegalStateException("预申请附件存储格式无效");
        }
        return attachments;
    }
}
