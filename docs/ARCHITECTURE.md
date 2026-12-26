# Architecture — Blinkit Flash Sale

## 1. High-level diagram

```text
                         ┌────────────────────────────┐
                         │         Clients            │
                         └─────────────┬──────────────┘
                                       │ HTTPS
          ┌────────────────────────────┼─────────────────────────────┐
          │                            │                             │
          ▼                            ▼                             ▼
┌───────────────────┐      ┌─────────────────────┐      ┌──────────────────────┐
│ inventory-service │◄─────│  checkout-service   │      │   catalog-service    │
│ (Render)          │ HTTP │  (Railway)          │      │   (Railway)          │
│ 8081              │ int. │  8083               │      │   8082               │
└────────┬──────────┘      └─────────┬───────────┘      └──────────┬───────────┘
         │                           │                             │
         │  ┌──────────────┐         │                             │
         ├─►│  PostgreSQL  │◄────────┤                             │
         │  │  (Neon)      │         │                             │
         │  │ schemas:     │         │                             │
         │  │ public,      │         │                             │
         │  │ checkout,    │         │                             │
         │  │ catalog,     │         │                             │
         │  │ notification │         │                             │
         │  └──────────────┘         │                             │
         │                           │                             │
         ├────────────┐              ├──────────────┐              │
         ▼            ▼              ▼              ▼              ▼
   ┌──────────┐  ┌──────────┐   ┌──────────┐   ┌──────────┐
   │  Redis   │  │ Outbox   │   │  Outbox  │   │  Redis   │
   │ (Upstash)│  │ relay    │   │  relay   │   │ (Upstash)│
   └──────────┘  └────┬─────┘   └────┬─────┘   └──────────┘
                      │              │
                      └──────┬───────┘
                             ▼
                    ┌──────────────────┐
                    │  Kafka API       │
                    │  (Redpanda)      │
                    │  topic:          │
                    │  flashsale.events│
                    └────────┬─────────┘
                             │
              ┌──────────────┴──────────────┐
              ▼                             ▼
   ┌────────────────────┐        ┌──────────────────────┐
   │  catalog-service   │        │ notification-worker  │
   │  StockEventConsumer│        │ NotificationConsumer │
   │  (idempotent)      │        │ (idempotent)         │
   └────────────────────┘        └──────────────────────┘