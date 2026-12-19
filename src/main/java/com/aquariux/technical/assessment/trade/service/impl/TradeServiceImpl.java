package com.aquariux.technical.assessment.trade.service.impl;

import com.aquariux.technical.assessment.trade.dto.internal.WalletMovementDto;
import com.aquariux.technical.assessment.trade.dto.request.TradeRequest;
import com.aquariux.technical.assessment.trade.dto.response.TradeResponse;
import com.aquariux.technical.assessment.trade.entity.CryptoPair;
import com.aquariux.technical.assessment.trade.entity.CryptoPrice;
import com.aquariux.technical.assessment.trade.entity.Trade;
import com.aquariux.technical.assessment.trade.enums.TradeType;
import com.aquariux.technical.assessment.trade.exception.InsufficientBalanceException;
import com.aquariux.technical.assessment.trade.exception.InvalidTradeException;
import com.aquariux.technical.assessment.trade.exception.PairNotFoundException;
import com.aquariux.technical.assessment.trade.exception.PriceUnavailableException;
import com.aquariux.technical.assessment.trade.exception.UserNotFoundException;
import com.aquariux.technical.assessment.trade.mapper.CryptoPairMapper;
import com.aquariux.technical.assessment.trade.mapper.CryptoPriceMapper;
import com.aquariux.technical.assessment.trade.mapper.TradeMapper;
import com.aquariux.technical.assessment.trade.mapper.UserMapper;
import com.aquariux.technical.assessment.trade.mapper.UserWalletMapper;
import com.aquariux.technical.assessment.trade.service.TradeServiceInterface;
import lombok.RequiredArgsConstructor;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class TradeServiceImpl implements TradeServiceInterface {
    private static final int AMOUNT_SCALE = 8;
    private static final int MAX_AMOUNT_PRECISION = 20;

    private final CryptoPairMapper cryptoPairMapper;
    private final CryptoPriceMapper cryptoPriceMapper;
    private final TradeMapper tradeMapper;
    private final UserMapper userMapper;
    private final UserWalletMapper userWalletMapper;

    private final Clock clock;

    @Override
    @Transactional
    public TradeResponse executeTrade(TradeRequest tradeRequest) {
        BigDecimal quantity = tradeRequest.getQuantity();

        if (quantity.signum() <= 0 || quantity.stripTrailingZeros().scale() > AMOUNT_SCALE) {
            throw new InvalidTradeException(
                    "Quantity must be positive with at most 8 decimal places");
        }

        Long userId = tradeRequest.getUserId();
        if (!userMapper.existsById(userId)) {
            throw new UserNotFoundException(userId);
        }

        String pairName = tradeRequest.getPairName().trim().toUpperCase(Locale.ROOT);
        CryptoPair pair = cryptoPairMapper.findActiveByPairName(pairName);
        if (pair == null) {
            throw new PairNotFoundException(pairName);
        }

        CryptoPrice price = cryptoPriceMapper.findLatestByCryptoPairId(pair.getId());
        if (price == null) {
            throw new PriceUnavailableException(pairName);
        }

        TradeType tradeType = tradeRequest.getTradeType();
        BigDecimal unitPrice = tradeType == TradeType.BUY ? price.getAskPrice() : price.getBidPrice();

        BigDecimal totalAmount = quantity.multiply(unitPrice).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);

        if (totalAmount.signum() <= 0 || quantity.stripTrailingZeros().scale() > AMOUNT_SCALE) {
            throw new InvalidTradeException("Trade value is too small to execute");
        }

        if (totalAmount.precision() > MAX_AMOUNT_PRECISION) {
            throw new InvalidTradeException("Trade value is too large");
        }

        updateWalletBalances(userId, pair, tradeType, quantity, totalAmount);

        Trade trade = Trade.builder()
                .userId(userId)
                .cryptoPairId(pair.getId())
                .tradeType(tradeType.name())
                .quantity(quantity)
                .price(unitPrice)
                .totalAmount(totalAmount)
                .tradeTime(LocalDateTime.now(clock))
                .build();

        tradeMapper.insertTrade(trade);

        return TradeResponse.builder()
                .tradeId(trade.getId())
                .userId(trade.getUserId())
                .pairName(pairName)
                .tradeType(trade.getTradeType())
                .quantity(trade.getQuantity())
                .price(trade.getPrice())
                .totalAmount(trade.getTotalAmount())
                .tradeTime(trade.getTradeTime())
                .build();
    }

    private void updateWalletBalances(
            Long userId, CryptoPair pair, TradeType tradeType, BigDecimal quantity, BigDecimal total) {
        List<WalletMovementDto> movements = tradeType == TradeType.BUY
                ? List.of(
                        WalletMovementDto.buy(pair.getQuoteSymbolId(), total),
                        WalletMovementDto.sell(pair.getBaseSymbolId(), quantity))
                : List.of(
                        WalletMovementDto.buy(pair.getBaseSymbolId(), quantity),
                        WalletMovementDto.sell(pair.getQuoteSymbolId(), total));

        movements.stream()
                .sorted(Comparator.comparing(WalletMovementDto::symbolId))
                .forEach(movement -> moveFunds(userId, movement, tradeType, pair.getPairName()));
    }

    private void moveFunds(Long userId, WalletMovementDto movement, TradeType tradeType, String pairName) {
        if (movement.isBuy()) {
            int updated = userWalletMapper.deductBalance(userId, movement.symbolId(), movement.amount());
            if (updated == 0) {
                throw new InsufficientBalanceException(tradeType.name(), pairName);
            }
        } else {
            if (userWalletMapper.addBalance(userId, movement.symbolId(), movement.amount()) > 0) {
                return;
            }
            try {
                userWalletMapper.insertWallet(userId, movement.symbolId(), movement.amount());
            } catch (DuplicateKeyException ex) {
                if (userWalletMapper.addBalance(userId, movement.symbolId(), movement.amount()) == 0) {
                    throw ex;
                }
            }
        }
    }
}