# Bookstore BE

Spring Boot API for a book catalog, per-user carts and orders. Public book search/listing; admin catalog management and order status updates. Authenticated users can manage their cart, check out and view their own orders.

## Built

- Catalog search, category filtering and pagination.
- Cart add/update/remove/clear.
- Checkout with stock deduction, order history and status transitions/cancellation.

## Caveats

- Users are seeded in memory (`admin`, `user`, `user2`) to demonstrate roles and order ownership; user management and production auth are outside this sample.
- Categories are strings, with no category admin; admin order history is not paginated. Kept the slice focused on the main catalog-to-checkout flow.
- One app and one H2 database; no cache, queue, outbox, replay, replicas or sharding. This sample demonstrates synchronous transactional correctness, not burst capacity or distributed recovery. Those need measured scale requirements and a wider failure model before adding infrastructure.
