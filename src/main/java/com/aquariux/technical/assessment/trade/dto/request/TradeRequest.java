package com.aquariux.technical.assessment.trade.dto.request;

import java.math.BigDecimal;

import com.aquariux.technical.assessment.trade.enums.TradeType;
import lombok.Data;

@Data
public class TradeRequest {
    private Long userId;
    private TradeType tradeType;
    private String pairName;
    private BigDecimal quantity;
}