package com.flightbooking.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.flightbooking.common.GlobalExceptionHandler;
import com.flightbooking.controller.RefundChangeController;
import com.flightbooking.entity.FlightSeat;
import com.flightbooking.entity.RefundChange;
import com.flightbooking.entity.Order;
import com.flightbooking.mapper.FlightMapper;
import com.flightbooking.mapper.FlightSeatMapper;
import com.flightbooking.mapper.OrderMapper;
import com.flightbooking.mapper.RefundChangeMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RefundRegressionTest {
    private final OrderMapper orders = mock(OrderMapper.class);
    private final FlightMapper flights = mock(FlightMapper.class);
    private final FlightSeatMapper seats = mock(FlightSeatMapper.class);
    private final RefundChangeMapper refundRecords = mock(RefundChangeMapper.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final TestingAuthenticationToken customer = new TestingAuthenticationToken(7L, null);
    private MockMvc api;

    @BeforeAll
    static void setUpMapperMetadata() {
        var mapping = new MapperBuilderAssistant(new MybatisConfiguration(), "refund-regression");
        TableInfoHelper.initTableInfo(mapping, FlightSeat.class);
    }

    @BeforeEach
    void setUp() {
        var service = new RefundChangeServiceImpl(orders, flights, seats, refundRecords, redis);
        api = MockMvcBuilders.standaloneSetup(new RefundChangeController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @ParameterizedTest
    @CsvSource({"1441,10,100", "1440,20,200", "1439,20,200", "121,20,200", "120,30,300", "119,30,300"})
    void feeTiersUseExactDepartureBoundariesAndIntegerYuan(int minutes, int rate, int fee) {
        LocalDateTime now = LocalDateTime.of(2026, 7, 1, 8, 0);
        Order order = issuedOrder(now.plusMinutes(minutes));
        order.setPrice(1003);

        var quote = RefundChangeServiceImpl.calculateQuote(order, now);

        assertThat(quote.feeRate()).isEqualTo(rate);
        assertThat(quote.refundFee()).isEqualTo(fee);
        assertThat(quote.refundAmount()).isEqualTo(1003 - fee);
    }

    @Test
    void quoteConfirmationAndRefundRecordUseTheSameAmounts() throws Exception {
        Order order = issuedOrder(LocalDateTime.now().plusHours(3));
        when(orders.selectOne(any())).thenReturn(order);
        when(seats.update(isNull(), any())).thenReturn(1);
        when(redis.opsForList()).thenReturn(mock());

        api.perform(get("/api/orders/11/refund-quote").principal(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.originalPrice").value(1000))
                .andExpect(jsonPath("$.data.feeRate").value(20))
                .andExpect(jsonPath("$.data.refundFee").value(200))
                .andExpect(jsonPath("$.data.refundAmount").value(800));
        verifyNoInteractions(seats, flights, refundRecords, redis);
        assertThat(order.getStatus()).isEqualTo("已出票");

        api.perform(post("/api/orders/refund").principal(customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId": 11, "expectedRefundAmount": 800}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.feeRate").value(20))
                .andExpect(jsonPath("$.data.refundFee").value(200))
                .andExpect(jsonPath("$.data.refundAmount").value(800));

        var record = ArgumentCaptor.forClass(RefundChange.class);
        verify(refundRecords).insert(record.capture());
        verify(seats).update(isNull(), any());
        verify(flights).update(isNull(), any());
        assertThat(record.getValue().getFee()).isEqualTo(200);
        assertThat(record.getValue().getRefundAmount()).isEqualTo(800);
        assertThat(order.getStatus()).isEqualTo("已取消");
    }

    @Test
    void staleConfirmationLeavesTheOrderIssued() throws Exception {
        Order order = issuedOrder(LocalDateTime.now().plusHours(3));
        when(orders.selectOne(any())).thenReturn(order);

        api.perform(post("/api/orders/refund").principal(customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId": 11, "expectedRefundAmount": 900}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(409));

        assertThat(order.getStatus()).isEqualTo("已出票");
        verifyNoInteractions(seats, flights, refundRecords, redis);
    }

    private static Order issuedOrder(LocalDateTime departure) {
        Order order = new Order();
        order.setId(11L);
        order.setUserId(7L);
        order.setFlightId(17L);
        order.setSeatId(31L);
        order.setStatus("已出票");
        order.setDepartureTime(departure);
        order.setPrice(1000);
        return order;
    }
}
