package com.nexus.pricing.decorators;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the Decorator pattern: add-ons wrap a base price
 * and each adds its own fee.
 */
@DisplayName("Price add-ons (Decorator pattern)")
class PriceDecoratorTest {

    private static final double DELTA = 0.0001;

    @Test
    @DisplayName("BasePrice returns the price it was created with")
    void basePrice_returnsPrice() {
        assertEquals(100.0, new BasePrice(100).getPrice(), DELTA);
    }

    @Test
    @DisplayName("Gift wrap adds 50")
    void giftWrap_addsFifty() {
        PriceComponent price = new GiftWrapDecorator(new BasePrice(100));
        assertEquals(150.0, price.getPrice(), DELTA);
    }

    @Test
    @DisplayName("Insurance adds 100")
    void insurance_addsHundred() {
        PriceComponent price = new InsuranceDecorator(new BasePrice(100));
        assertEquals(200.0, price.getPrice(), DELTA);
    }

    @Test
    @DisplayName("Decorators stack: gift wrap + insurance adds 150")
    void decoratorsStack() {
        PriceComponent price = new InsuranceDecorator(new GiftWrapDecorator(new BasePrice(100)));
        assertEquals(250.0, price.getPrice(), DELTA);
    }

    @Test
    @DisplayName("Wrapping order does not change the result")
    void wrappingOrderDoesNotMatter() {
        PriceComponent a = new InsuranceDecorator(new GiftWrapDecorator(new BasePrice(100)));
        PriceComponent b = new GiftWrapDecorator(new InsuranceDecorator(new BasePrice(100)));
        assertEquals(a.getPrice(), b.getPrice(), DELTA);
    }

    @Test
    @DisplayName("Same decorator can be applied twice")
    void sameDecoratorTwice() {
        PriceComponent price = new GiftWrapDecorator(new GiftWrapDecorator(new BasePrice(100)));
        assertEquals(200.0, price.getPrice(), DELTA);
    }
}
