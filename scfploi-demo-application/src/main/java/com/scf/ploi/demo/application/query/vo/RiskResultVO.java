package com.scf.ploi.demo.application.query.vo;

import lombok.Data;

import java.util.List;

@Data
public class RiskResultVO {

    private boolean passed;
    private List<String> reasons;
}
