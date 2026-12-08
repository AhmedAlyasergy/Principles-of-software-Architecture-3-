# Component: Pricing & Promotions

**Owner:** Ahmed Fawzy Alyasergy

## Responsibility
Works out the final price of a product or order. It applies a pricing strategy (Normal, VIP, Black Friday, Bulk, Subscription), adds optional services (gift wrap, insurance), and applies tax from the global configuration.

## Patterns
Strategy (pricing/strategies), Decorator (pricing/decorators), Singleton (GlobalConfigManager)

## External data / systems
Firestore product data (via persistence.FirestoreGateway (+ persistence.FirebaseService))

## Depends on
Core platform (models.Product, persistence.FirestoreGateway (+ persistence.FirebaseService)); Order Management (pricing.models.Order)

## Files in this component
- `src/main/java/com/nexus/pricing/controller/PricingController.java`
- `src/main/java/com/nexus/pricing/decorators/BasePrice.java`
- `src/main/java/com/nexus/pricing/decorators/GiftWrapDecorator.java`
- `src/main/java/com/nexus/pricing/decorators/InsuranceDecorator.java`
- `src/main/java/com/nexus/pricing/decorators/PriceComponent.java`
- `src/main/java/com/nexus/pricing/decorators/PriceDecorator.java`
- `src/main/java/com/nexus/pricing/manager/PricingManager.java`
- `src/main/java/com/nexus/pricing/singleton/GlobalConfigManager.java`
- `src/main/java/com/nexus/pricing/strategies/BlackFridayPricing.java`
- `src/main/java/com/nexus/pricing/strategies/BulkPricing.java`
- `src/main/java/com/nexus/pricing/strategies/NormalPricing.java`
- `src/main/java/com/nexus/pricing/strategies/PricingStrategy.java`
- `src/main/java/com/nexus/pricing/strategies/SubscriptionPricing.java`
- `src/main/java/com/nexus/pricing/strategies/VIPPricing.java`
- `src/main/resources/static/pricing.html`
