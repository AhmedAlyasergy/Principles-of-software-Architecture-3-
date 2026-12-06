# Component: Order Management

**Owner:** Reem Hussien

## Responsibility
Creates normal, bulk and subscription orders, prices them through the Pricing module, handles checkout and cancellation, and keeps order history.

## Patterns
Factory Method (OrderFactory), Command (CancelOrderCommand)

## External data / systems
In-memory order store in pricing.manager.OrderController

## Depends on
Pricing (strategies used by order types). Note: package com.nexus.orders is an older copy of this module that nothing else references. It is kept unchanged and is marked for review as technical debt.

## Files in this component
- `src/main/java/com/nexus/orders/BulkOrder.java`
- `src/main/java/com/nexus/orders/CancelOrderCommand.java`
- `src/main/java/com/nexus/orders/NormalOrder.java`
- `src/main/java/com/nexus/orders/Order.java`
- `src/main/java/com/nexus/orders/OrderController.java`
- `src/main/java/com/nexus/orders/OrderItem.java`
- `src/main/java/com/nexus/orders/OrderStatus.java`
- `src/main/java/com/nexus/orders/OrderType.java`
- `src/main/java/com/nexus/orders/SubscriptionOrder.java`
- `src/main/java/com/nexus/orders/factory/BulkOrderCreator.java`
- `src/main/java/com/nexus/orders/factory/NormalOrderCreator.java`
- `src/main/java/com/nexus/orders/factory/OrderCreator.java`
- `src/main/java/com/nexus/orders/factory/SubscriptionOrderCreator.java`
- `src/main/java/com/nexus/orders/pricing/BulkPricingStrategy.java`
- `src/main/java/com/nexus/orders/pricing/NormalPricingStrategy.java`
- `src/main/java/com/nexus/orders/pricing/PricingStrategy.java`
- `src/main/java/com/nexus/orders/pricing/SubscriptionPricingStrategy.java`
- `src/main/java/com/nexus/pricing/controller/OrderManagementController.java`
- `src/main/java/com/nexus/pricing/manager/CancelOrderCommand.java`
- `src/main/java/com/nexus/pricing/manager/OrderController.java`
- `src/main/java/com/nexus/pricing/manager/OrderFactory.java`
- `src/main/java/com/nexus/pricing/models/Order.java`
- `src/main/java/com/nexus/pricing/models/OrderItem.java`
- `src/main/java/com/nexus/pricing/models/OrderStatus.java`
- `src/main/java/com/nexus/pricing/models/OrderType.java`
- `src/main/resources/static/checkout.html`
- `src/main/resources/static/order.html`
