# FuelOrder lifecycle and Postman execution order

> **Status: derived from the code, not verified against running services.** Every rule below was read from the
> Ordering, Fulfillment, Payment and Equipment sources (see section 8). The execution order in section 6 has not been
> run end to end.

Existing documentation this page builds on (not repeated here):

- Class model and enum: `docs/diagrams/ordering.puml` (lists `OrderStatus` but not the transitions).
- Table and column notes: `docs/diagrams/database/ordering-service.dbml` (`status` column of `fuel_orders`).
- Delivery and driver/vehicle model: `docs/diagrams/fulfillment.puml`.
- Local ports for `iam` (8089) and the shared database: `docs/T10.01-iam-service-extraction.md`.
- Request catalogue: `docs/postman/FuelBridge-API.postman_collection.json` and `FuelBridge-Local.postman_environment.json`.

## 1. States

`OrderStatus` (`fuelbridge-ordering-service`, `domain/model/valueobjects/OrderStatus.java`):

```
PENDING, CONFIRMED, DISPATCHED, PENDING_PAYMENT, PAID, IN_PROGRESS, DELIVERED, CANCELLED
```

`IN_PROGRESS` and `DELIVERED` are never assigned by any method of `FuelOrder` or by any service. They exist in the
enum only. (Equipment treats `PAID`, `DELIVERED` and `CANCELLED` as closed statuses.)

## 2. Transitions

Every transition lives in the `FuelOrder` aggregate (`domain/model/aggregates/FuelOrder.java`) and is exposed by
`FuelOrdersController` in the Ordering service. A transition from the wrong state returns **409** (`FUELORDER_CONFLICT`);
an unknown order returns **404**.

| Method | Endpoint (Ordering) | Required state | Resulting state | Called by |
|---|---|---|---|---|
| constructor | `POST /api/v1/fuel-orders` | none (product must exist in Inventory, else 404) | `PENDING` | Client |
| constructor | `POST /api/v1/fuel-requests/{id}/accept` | the **request** must be `PENDING` | `PENDING` (request becomes `APPROVED`) | Client |
| `confirm()` | `POST /api/v1/fuel-orders/{id}/confirm` | `PENDING` | `CONFIRMED` | Client |
| `cancel()` | `POST /api/v1/fuel-orders/{id}/cancel` | `PENDING` or `CONFIRMED` | `CANCELLED` | Client |
| `dispatch()` | `POST /api/v1/fuel-orders/{id}/dispatch` | `PENDING` | `DISPATCHED` | Fulfillment (saga step, inside `POST /deliveries`); also callable by a client |
| `revertDispatch()` | `POST /api/v1/fuel-orders/{id}/revert-dispatch` | `DISPATCHED` | `PENDING` | Fulfillment (saga compensation when its own transaction fails) |
| `receive()` | `POST /api/v1/fuel-orders/{id}/receive` | `DISPATCHED` | `PENDING_PAYMENT` | Fulfillment (inside `POST /deliveries/{id}/complete`); also callable by a client |
| `markPaid()` | `POST /api/v1/fuel-orders/{id}/mark-paid` | `PENDING_PAYMENT` | `PAID` | Payment (inside `POST /payments/{id}/complete`); also callable by a client |

State diagram:

```
            confirm()              cancel()
   PENDING ─────────► CONFIRMED ─────────► CANCELLED
     │  ▲                                     ▲
     │  └──── revertDispatch() ──┐            │ cancel()
     │ dispatch()                │            │
     ▼                           │            │
  DISPATCHED ────────────────────┘      (from PENDING too)
     │ receive()
     ▼
  PENDING_PAYMENT ──markPaid()──► PAID
```

Who maps what: `confirm` and `cancel` throw `IllegalOrderStateTransitionException` (mapped to 409 by
`OrderingExceptionHandler`); `dispatch`, `receive`, `markPaid` and `revertDispatch` are requested by other services, so
the service returns the conflict as a result instead of an exception. The clients of those calls translate 409 into a
`REJECTED` outcome.

### CONFIRMED is terminal for the payment flow

`confirm()` moves the order to `CONFIRMED`, but `dispatch()` requires `PENDING`. The only transition out of
`CONFIRMED` is `cancel()`. A confirmed order can therefore never be dispatched, received or paid. Creating a delivery
for it fails with 409 (`Order N is not pending assignment`).

To take an order to `PAID`, **do not call confirm**. Confirm and cancel belong to a different branch that ends in
`CANCELLED`.

## 3. Validations on `POST /api/v1/deliveries` (Fulfillment)

`DeliveryCommandServiceImpl.handle(CreateDeliveryCommand)`, in the order the code checks them:

| # | Check | Failure |
|---|---|---|
| 1 | Driver and vehicle exist | 404 |
| 2 | Both belong to the `providerId` in the body | 409 |
| 3 | Driver and vehicle status is `AVAILABLE` or `ACTIVE` | 409 |
| 4 | No delivery exists yet for `orderId` | 409 |
| 5 | Order exists in Ordering **and** its `providerId` equals the body's | 404 (Ordering unreachable: error) |
| 6 | Vehicle `capacity` >= order `requestedQuantity` | 409 |
| 7 | Order status is `PENDING` | 409 |
| 8 | Inventory reserves `requestedQuantity` of the order's product | 409 (insufficient stock or unknown product); Inventory unreachable: error |

Side effects when it succeeds: driver becomes `ASSIGNED`, vehicle `IN_ROUTE`, the delivery is saved already
`DISPATCHED`, and Ordering moves the order `PENDING` -> `DISPATCHED`. If the local transaction then fails, the stock is
released and `revert-dispatch` is called. `scheduledDate` is not validated.

`POST /deliveries/{id}/complete` requires the order to be `DISPATCHED` (409 otherwise), registers the received quantity
in Equipment when the order has an `equipmentId`, calls `receive` (order -> `PENDING_PAYMENT`), and frees the driver and
vehicle. `POST /deliveries/{id}/dispatch` and `/fail` have no state guard and do not touch the order, the stock or the
driver and vehicle.

## 4. Validations on `POST /api/v1/payments` and `/{id}/complete` (Payment)

`POST /payments`: only checks that no payment exists for `orderId` (409). It does **not** check that the order exists
or what state it is in.

`POST /payments/{id}/complete`:

1. The payment exists (404).
2. Payment calls Ordering `mark-paid` for the payment's order, relaying the caller's `Authorization` header.
   Ordering 409 -> 409, Ordering 404 -> 404, anything else (including timeouts) -> unexpected error.
3. Only if Ordering applied the transition, the payment becomes `COMPLETED` with the `transactionReference`.

So completion needs the order in `PENDING_PAYMENT`. The payment's own status is not checked. Completing twice fails the
second time only because the order is already `PAID`.

The other payment transitions are guarded by payment status: `refund` needs `COMPLETED`, `fail` needs `PENDING`
(both 409 otherwise).

## 5. Sequence: PENDING to PAID

Two valid paths. Both avoid `confirm`.

**Path A: through Fulfillment and Payment (the real flow)**

| Step | Request | Service | Order status afterwards |
|---|---|---|---|
| 1 | Register a fuel product, an equipment, a vehicle and a driver for the same provider | Inventory, Equipment, Fulfillment | none yet |
| 2 | `POST /api/v1/fuel-orders` | Ordering | `PENDING` |
| 3 | `POST /api/v1/deliveries` | Fulfillment (calls Inventory and Ordering `dispatch`) | `DISPATCHED` |
| 4 | `POST /api/v1/deliveries/{id}/complete` | Fulfillment (calls Equipment and Ordering `receive`) | `PENDING_PAYMENT` |
| 5 | `POST /api/v1/payments` | Payment | `PENDING_PAYMENT` |
| 6 | `POST /api/v1/payments/{id}/complete` | Payment (calls Ordering `mark-paid`) | `PAID` |

**Path B: driving Ordering directly (no delivery, no payment record)**

`POST /fuel-orders` (or `POST /fuel-requests/{id}/accept`), then `/dispatch`, `/receive`, `/mark-paid` on the order.

## 6. Local ports

From `docker-compose.yml` (host port, bound to `127.0.0.1`, maps to container port 8080):

| Service | Host port | Role here |
|---|---|---|
| platform (monolith) | 8080 | Gateway for the legacy paths; own copy of IAM |
| catalog | 8081 | Provider ratings |
| notification | 8082 | |
| reporting | 8083 | Analytics |
| equipment | 8084 | Equipment, fuel receipts |
| inventory | 8085 | Fuel products, stock reservation |
| **payment** | **8086** | Payments |
| **fulfillment** | **8087** | Deliveries, drivers, vehicles |
| ordering | 8088 | Fuel orders and requests |
| iam | 8089 | Users and companies |
| gateway | 8090 | Single entry point |

The Postman environment `baseUrl` points to 8080, `iamUrl` to 8089, `paymentUrl` to 8086 and `fulfillmentUrl` to 8087.
Between containers every service is reached as `http://<name>:8080`.

## 7. Running the Postman collection from a clean database

> **The folders are not in execution order inside the collection.** Fuel Orders comes before Fuel Products and
> Equipment, and Deliveries comes before Vehicles and Drivers. Running the collection top to bottom fails. Run the
> requests in the order below, selecting them by hand or in a custom runner order.
>
> **"Crear pedido" and "Crear solicitud" are sent more than once** (twice each, see the table). Each send overwrites
> `fuelOrderId` / `fuelRequestId`; the Postman runner cannot repeat a request, so send them manually.

Variables are filled by the `test` scripts of the register/create requests. Companies come from `iamBuyerCompanyId` and
`iamProviderCompanyId` (set by the IAM Service folder), so that folder must run first.

| # | Folder > request | Notes |
|---|---|---|
| 1 | Authentication: Registrar usuario, Iniciar sesión, Solicitar recuperación, Restablecer contraseña | Sign-in stores `token` and `userId` |
| 2 | Users: all five requests | |
| 3 | Buyer Companies, then Provider Companies | "Registrar" first in each; stores `buyerCompanyId` / `providerCompanyId` |
| 4 | IAM Service: whole folder, in its order | Stores `iamBuyerCompanyId` and `iamProviderCompanyId` |
| 5 | Fuel Products: Registrar producto de combustible | Stores `fuelProductId` (provider = `iamProviderCompanyId`) |
| 6 | Equipment: Registrar equipo | Stores `equipmentId` |
| 7 | Vehicles: Registrar vehículo | Stores `vehicleId` |
| 8 | Drivers: Registrar conductor | Stores `driverId` |
| 9 | Fuel Orders: **Crear pedido** (send 1), Confirmar pedido, Cancelar pedido | Order 1: `PENDING` -> `CONFIRMED` -> `CANCELLED` |
| 10 | Fuel Requests: **Crear solicitud** (send 1), Rechazar solicitud | Request 1 ends `REJECTED` |
| 11 | Fuel Requests: **Crear solicitud** (send 2), Aceptar solicitud | Creates order 2 and stores it as `fuelOrderId` |
| 12 | Fuel Orders: Despachar pedido, Registrar recepción del pedido, Marcar pedido como pagado | Order 2 ends `PAID` (path B) |
| 13 | Payments: Registrar pago, Marcar pago como fallido | Registers a payment for order 2, still `PENDING`, then fails it. `fail` needs `PENDING` |
| 14 | Fuel Orders: **Crear pedido** (send 2) | Order 3, `PENDING`; overwrites `fuelOrderId` |
| 15 | Deliveries: Programar entrega, Despachar entrega, Completar entrega | Order 3 ends `PENDING_PAYMENT` |
| 16 | Payments: Registrar pago (second), Completar pago, Reembolsar pago | Order 3 ends `PAID`; `refund` needs `COMPLETED` |
| 17 | Deliveries: Registrar entrega fallida | Only sets the delivery to `FAILED`; no state guard |
| 18 | Provider Ratings: Calificar proveedor, Actualizar calificación | Stores `ratingId` |
| 19 | All remaining GET and list requests | Orders, Payments, Deliveries, Vehicles, Drivers, Fuel Products, Equipment, Analytics |
| 20 | Fuel Products and Equipment: Actualizar, Actualizar stock, Asignar proveedor, Registrar recepción | Any time after steps 5 and 6 |
| 21 | Vehicles, Drivers, Fuel Products, Equipment: Eliminar | Last. Equipment delete returns 409 while the equipment is in an order that is not `PAID`, `DELIVERED` or `CANCELLED` |
| 22 | Cerrar sesión | |

Crear pedido is sent at steps 9 and 14, and Crear solicitud at steps 10 and 11.

The stock reservation in step 15 takes the whole `availableStock` registered in step 5. Run it once per clean
database, or raise the stock first with "Actualizar stock".

## 8. Known limitations

- **Two Users requests still use company 101.** "Consultar usuario de una empresa" (service token) and its 404
  counterpart keep the seeded company `101` (and `999999`). They work on a clean database because "Registrar usuario"
  creates the user with `companyId: 101` and sign-up does not check that the company exists; their test also asserts
  `companyId` equals 101. Changing them would break requests that already pass.
- **The order in section 7 is deduced from the code and not verified against running services.** Steps 11, 15 and 16
  chain calls across Fulfillment, Ordering, Inventory, Equipment and Payment and are the most likely to need
  adjustment.
- Dates in the Postman bodies are generated (`futureDate`, today + 30 days), but no service validates them.
- Failing a delivery (`/deliveries/{id}/fail`) does not release the driver, vehicle, stock or order, as coded today.
- `IN_PROGRESS` and `DELIVERED` are unused enum values (section 1).

## 9. Sources read

- Ordering: `FuelOrder.java`, `OrderStatus.java`, `FuelOrderCommandServiceImpl.java`, `FuelRequestService.java`,
  `FuelOrdersController.java`, `OrderingExceptionHandler.java`.
- Fulfillment: `DeliveryCommandServiceImpl.java`, `Delivery.java`, `OrderingServiceFuelOrders.java`.
- Payment: `PaymentCommandServiceImpl.java`, `OrderingServiceFuelOrders.java`.
- Equipment: `OrderingServiceEquipmentOrders.java`, `Equipment.java`.
- `docker-compose.yml`.
