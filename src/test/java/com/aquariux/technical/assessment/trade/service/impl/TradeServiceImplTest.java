package com.aquariux.technical.assessment.trade.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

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

@ExtendWith(MockitoExtension.class)
class TradeServiceImplTest {
    private static final Long USER_ID = 1L;
    private static final Long PAIR_ID = 10L;
    private static final Long BTC_ID = 1L;
    private static final Long USDT_ID = 3L;
    private static final String PAIR_NAME = "BTCUSDT";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 19, 12, 0);

    @Mock
    private CryptoPairMapper cryptoPairMapper;
    @Mock
    private CryptoPriceMapper cryptoPriceMapper;
    @Mock
    private TradeMapper tradeMapper;
    @Mock
    private UserMapper userMapper;
    @Mock
    private UserWalletMapper userWalletMapper;

    private TradeServiceImpl tradeService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-19T12:00:00Z"), ZoneOffset.UTC);
        tradeService = new TradeServiceImpl(
                cryptoPairMapper, cryptoPriceMapper, tradeMapper, userMapper, userWalletMapper, clock);
    }

    @Nested
    class BuyTests {
        @Test
        void shouldBuyAtAskPricedeductBalanceingQuoteAndaddBalanceingBase() {
            givenUserExists();
            givenPair(BTC_ID, USDT_ID);
            givenPrice("59999.00", "60000.10");
            when(userWalletMapper.deductBalance(eq(USER_ID), eq(USDT_ID), amountOf("30000.05"))).thenReturn(1);
            when(userWalletMapper.addBalance(eq(USER_ID), eq(BTC_ID), amountOf("0.5"))).thenReturn(1);

            TradeResponse response = tradeService.executeTrade(request(TradeType.BUY, "0.5"));

            assertThat(response.getPrice()).isEqualByComparingTo("60000.10");
            assertThat(response.getTotalAmount()).isEqualByComparingTo("30000.05");
            assertThat(response.getTradeType()).isEqualTo("BUY");
            assertThat(response.getTradeTime()).isEqualTo(NOW);
        }

        @Test
        void shouldRecordTradeWithExecutionPriceAndTimestamp() {
            givenUserExists();
            givenPair(BTC_ID, USDT_ID);
            givenPrice("59999.00", "60000.00");
            when(userWalletMapper.deductBalance(eq(USER_ID), eq(USDT_ID), any())).thenReturn(1);
            when(userWalletMapper.addBalance(eq(USER_ID), eq(BTC_ID), any())).thenReturn(1);

            tradeService.executeTrade(request(TradeType.BUY, "0.1"));

            ArgumentCaptor<Trade> captor = ArgumentCaptor.forClass(Trade.class);
            verify(tradeMapper).insertTrade(captor.capture());
            Trade saved = captor.getValue();
            assertThat(saved.getUserId()).isEqualTo(USER_ID);
            assertThat(saved.getCryptoPairId()).isEqualTo(PAIR_ID);
            assertThat(saved.getTradeType()).isEqualTo("BUY");
            assertThat(saved.getPrice()).isEqualByComparingTo("60000.00");
            assertThat(saved.getTotalAmount()).isEqualByComparingTo("6000");
            assertThat(saved.getTradeTime()).isEqualTo(NOW);
        }

        @Test
        void shouldNormalisePairNameToUpperCase() {
            givenUserExists();
            givenPair(BTC_ID, USDT_ID);
            givenPrice("59999.00", "60000.00");
            when(userWalletMapper.deductBalance(eq(USER_ID), eq(USDT_ID), any())).thenReturn(1);
            when(userWalletMapper.addBalance(eq(USER_ID), eq(BTC_ID), any())).thenReturn(1);
            TradeRequest request = request(TradeType.BUY, "0.1");
            request.setPairName(" btcusdt ");

            TradeResponse response = tradeService.executeTrade(request);

            assertThat(response.getPairName()).isEqualTo(PAIR_NAME);
        }
    }

    @Nested
    class SellTests {
        @Test
        void shouldSellAtBidPricedeductBalanceingBaseAndaddBalanceingQuote() {
            givenUserExists();
            givenPair(BTC_ID, USDT_ID);
            givenPrice("59999.00", "60000.10");
            when(userWalletMapper.deductBalance(eq(USER_ID), eq(BTC_ID), amountOf("1"))).thenReturn(1);
            when(userWalletMapper.addBalance(eq(USER_ID), eq(USDT_ID), amountOf("59999"))).thenReturn(1);

            TradeResponse response = tradeService.executeTrade(request(TradeType.SELL, "1"));

            assertThat(response.getPrice()).isEqualByComparingTo("59999.00");
            assertThat(response.getTotalAmount()).isEqualByComparingTo("59999");
        }
    }

    @Nested
    class WalletUpdatesTests {
        @Test
        void shouldCreateWalletWhenUserAcquiresCoinForTheFirstTime() {
            givenUserExists();
            givenPair(BTC_ID, USDT_ID);
            givenPrice("59999.00", "60000.00");
            when(userWalletMapper.deductBalance(eq(USER_ID), eq(USDT_ID), any())).thenReturn(1);
            when(userWalletMapper.addBalance(eq(USER_ID), eq(BTC_ID), any())).thenReturn(0);

            tradeService.executeTrade(request(TradeType.BUY, "0.5"));

            verify(userWalletMapper).insertWallet(eq(USER_ID), eq(BTC_ID), amountOf("0.5"));
        }

        @Test
        void shouldAddToExistingWalletWhenConcurrentTradeCreatedItFirst() {
            givenUserExists();
            givenPair(BTC_ID, USDT_ID);
            givenPrice("59999.00", "60000.00");
            when(userWalletMapper.deductBalance(eq(USER_ID), eq(USDT_ID), any())).thenReturn(1);
            when(userWalletMapper.addBalance(eq(USER_ID), eq(BTC_ID), any())).thenReturn(0, 1);
            when(userWalletMapper.insertWallet(eq(USER_ID), eq(BTC_ID), any()))
                    .thenThrow(new DuplicateKeyException("wallet already exists"));

            tradeService.executeTrade(request(TradeType.BUY, "0.5"));

            verify(userWalletMapper, org.mockito.Mockito.times(2))
                    .addBalance(eq(USER_ID), eq(BTC_ID), amountOf("0.5"));
            verify(tradeMapper).insertTrade(any(Trade.class));
        }

        @Test
        void shouldTouchWalletsInAscendingSymbolIdOrderToAvoidDeadlocks() {
            // Quote symbol id (1) is lower than base symbol id (3), the opposite of the
            // BTC/USDT case.
            givenUserExists();
            givenPair(3L, 1L);
            givenPrice("99.00", "100.00");
            when(userWalletMapper.deductBalance(eq(USER_ID), eq(1L), any())).thenReturn(1);
            when(userWalletMapper.addBalance(eq(USER_ID), eq(3L), any())).thenReturn(1);

            tradeService.executeTrade(request(TradeType.BUY, "2"));

            InOrder order = inOrder(userWalletMapper);
            order.verify(userWalletMapper).deductBalance(eq(USER_ID), eq(1L), any());
            order.verify(userWalletMapper).addBalance(eq(USER_ID), eq(3L), any());
        }

        @Test
        void shouldRoundTotalAmountToEightDecimalsHalfUp() {
            givenUserExists();
            givenPair(BTC_ID, USDT_ID);
            givenPrice("59999.00", "60000.10");
            when(userWalletMapper.deductBalance(eq(USER_ID), eq(USDT_ID), amountOf("0.00540001"))).thenReturn(1);
            when(userWalletMapper.addBalance(eq(USER_ID), eq(BTC_ID), any())).thenReturn(1);

            TradeResponse response = tradeService.executeTrade(request(TradeType.BUY, "0.00000009"));

            assertThat(response.getTotalAmount()).isEqualByComparingTo("0.00540001");
        }
    }

    @Nested
    class ExceptionTests {
        @Test
        void shouldRejectBuyWhenQuoteBalanceIsInsufficient() {
            givenUserExists();
            givenPair(BTC_ID, USDT_ID);
            givenPrice("59999.00", "60000.00");
            when(userWalletMapper.addBalance(eq(USER_ID), eq(BTC_ID), any())).thenReturn(1);
            when(userWalletMapper.deductBalance(eq(USER_ID), eq(USDT_ID), any())).thenReturn(0);

            assertThatThrownBy(() -> tradeService.executeTrade(request(TradeType.BUY, "1")))
                    .isInstanceOf(InsufficientBalanceException.class);

            verify(tradeMapper, never()).insertTrade(any(Trade.class));
        }

        @Test
        void shouldRejectSellWhenUserHasNoBalanceOrNotEnoughOfTheCoin() {
            givenUserExists();
            givenPair(BTC_ID, USDT_ID);
            givenPrice("59999.00", "60000.00");
            when(userWalletMapper.deductBalance(eq(USER_ID), eq(BTC_ID), any())).thenReturn(0);

            assertThatThrownBy(() -> tradeService.executeTrade(request(TradeType.SELL, "1")))
                    .isInstanceOf(InsufficientBalanceException.class);

            verify(userWalletMapper, never()).addBalance(any(), any(), any());
            verify(tradeMapper, never()).insertTrade(any(Trade.class));
        }

        @Test
        void shouldRejectUnknownUser() {
            when(userMapper.existsById(USER_ID)).thenReturn(false);

            assertThatThrownBy(() -> tradeService.executeTrade(request(TradeType.BUY, "1")))
                    .isInstanceOf(UserNotFoundException.class);

            verifyNoInteractions(cryptoPairMapper, userWalletMapper, tradeMapper);
        }

        @Test
        void shouldRejectUnsupportedPair() {
            givenUserExists();
            when(cryptoPairMapper.findActiveByPairName(PAIR_NAME)).thenReturn(null);

            assertThatThrownBy(() -> tradeService.executeTrade(request(TradeType.BUY, "1")))
                    .isInstanceOf(PairNotFoundException.class);

            verifyNoInteractions(cryptoPriceMapper, userWalletMapper, tradeMapper);
        }

        @Test
        void shouldRejectTradeWhenNoPriceIsAvailable() {
            givenUserExists();
            givenPair(BTC_ID, USDT_ID);
            when(cryptoPriceMapper.findLatestByCryptoPairId(PAIR_ID)).thenReturn(null);

            assertThatThrownBy(() -> tradeService.executeTrade(request(TradeType.BUY, "1")))
                    .isInstanceOf(PriceUnavailableException.class);

            verifyNoInteractions(userWalletMapper, tradeMapper);
        }

        @Test
        void shouldRejectTradeWhoseValueRoundsToZero() {
            givenUserExists();
            givenPair(BTC_ID, USDT_ID);
            givenPrice("0.05", "0.10");

            assertThatThrownBy(() -> tradeService.executeTrade(request(TradeType.BUY, "0.00000001")))
                    .isInstanceOf(InvalidTradeException.class);

            verifyNoInteractions(userWalletMapper);
            verify(tradeMapper, never()).insertTrade(any(Trade.class));
        }

        @Test
        void shouldRejectQuantityWithMoreThanEightDecimals() {
            assertThatThrownBy(() -> tradeService.executeTrade(request(TradeType.BUY, "0.000000001")))
                    .isInstanceOf(InvalidTradeException.class);

            verifyNoInteractions(userMapper, cryptoPairMapper, cryptoPriceMapper, userWalletMapper, tradeMapper);
        }
    }

    // ============== Helper test functions ==============
    private void givenUserExists() {
        when(userMapper.existsById(USER_ID)).thenReturn(true);
    }

    private void givenPair(Long baseSymbolId, Long quoteSymbolId) {
        CryptoPair pair = new CryptoPair();
        pair.setId(PAIR_ID);
        pair.setBaseSymbolId(baseSymbolId);
        pair.setQuoteSymbolId(quoteSymbolId);
        pair.setPairName(PAIR_NAME);
        pair.setActive(true);
        when(cryptoPairMapper.findActiveByPairName(PAIR_NAME)).thenReturn(pair);
    }

    private void givenPrice(String bid, String ask) {
        CryptoPrice price = new CryptoPrice();
        price.setCryptoPairId(PAIR_ID);
        price.setBidPrice(new BigDecimal(bid));
        price.setAskPrice(new BigDecimal(ask));
        when(cryptoPriceMapper.findLatestByCryptoPairId(PAIR_ID)).thenReturn(price);
    }

    private static TradeRequest request(TradeType type, String quantity) {
        TradeRequest request = new TradeRequest();
        request.setUserId(USER_ID);
        request.setPairName(PAIR_NAME);
        request.setTradeType(type);
        request.setQuantity(new BigDecimal(quantity));
        return request;
    }

    private static BigDecimal amountOf(String value) {
        BigDecimal expected = new BigDecimal(value);
        return argThat(actual -> actual != null && actual.compareTo(expected) == 0);
    }
}
