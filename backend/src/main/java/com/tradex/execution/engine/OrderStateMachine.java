package com.tradex.execution.engine;

import com.tradex.common.enums.OrderStatus;
import com.tradex.common.exception.TradeXException;
import org.springframework.http.HttpStatus;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Explicit, single-source-of-truth order lifecycle state machine.
 * Enforces that terminal states are immutable and prevents illegal transitions
 * (e.g. cancelling an already-filled order or double-filling an order).
 */
public final class OrderStateMachine {

    private static final Set<OrderStatus> TERMINAL_STATES = EnumSet.of(
            OrderStatus.FILLED,
            OrderStatus.CANCELLED,
            OrderStatus.REJECTED,
            OrderStatus.EXPIRED
    );

    private static final Set<OrderStatus> MODIFIABLE_STATES = EnumSet.of(
            OrderStatus.OPEN,
            OrderStatus.TRIGGER_PENDING,
            OrderStatus.PARTIALLY_FILLED
    );

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = new EnumMap<>(OrderStatus.class);

    static {
        ALLOWED.put(OrderStatus.CREATED, EnumSet.of(OrderStatus.VALIDATED, OrderStatus.REJECTED));
        ALLOWED.put(OrderStatus.VALIDATED, EnumSet.of(
                OrderStatus.OPEN, OrderStatus.TRIGGER_PENDING, OrderStatus.PARTIALLY_FILLED,
                OrderStatus.FILLED, OrderStatus.CANCELLED, OrderStatus.REJECTED, OrderStatus.EXPIRED));
        ALLOWED.put(OrderStatus.TRIGGER_PENDING, EnumSet.of(
                OrderStatus.OPEN, OrderStatus.FILLED, OrderStatus.PARTIALLY_FILLED,
                OrderStatus.CANCELLED, OrderStatus.EXPIRED, OrderStatus.REJECTED));
        ALLOWED.put(OrderStatus.OPEN, EnumSet.of(
                OrderStatus.PARTIALLY_FILLED, OrderStatus.FILLED,
                OrderStatus.CANCELLED, OrderStatus.EXPIRED, OrderStatus.REJECTED));
        ALLOWED.put(OrderStatus.PARTIALLY_FILLED, EnumSet.of(
                OrderStatus.PARTIALLY_FILLED, OrderStatus.FILLED,
                OrderStatus.CANCELLED, OrderStatus.EXPIRED));
        ALLOWED.put(OrderStatus.FILLED, EnumSet.noneOf(OrderStatus.class));
        ALLOWED.put(OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class));
        ALLOWED.put(OrderStatus.REJECTED, EnumSet.noneOf(OrderStatus.class));
        ALLOWED.put(OrderStatus.EXPIRED, EnumSet.noneOf(OrderStatus.class));
    }

    private OrderStateMachine() {}

    public static boolean isTerminal(OrderStatus status) {
        return status != null && TERMINAL_STATES.contains(status);
    }

    public static boolean isCancellable(OrderStatus status) {
        return canTransition(status, OrderStatus.CANCELLED);
    }

    public static boolean isModifiable(OrderStatus status) {
        return status != null && MODIFIABLE_STATES.contains(status);
    }

    public static boolean canTransition(OrderStatus from, OrderStatus to) {
        if (from == null || to == null) return false;
        return ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public static void requireTransition(OrderStatus from, OrderStatus to) {
        if (!canTransition(from, to)) {
            throw new TradeXException(
                    "Invalid order state transition: " + from + " -> " + to,
                    HttpStatus.CONFLICT,
                    "INVALID_ORDER_STATE_TRANSITION");
        }
    }
}
