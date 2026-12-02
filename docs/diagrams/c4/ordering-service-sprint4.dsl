/*
 * FuelBridge - C4 Component Diagram de Ordering Service (Sprint 4: T10.02, T10.04b y T10.05)
 * Muestra solo los contenedores con los que Ordering Service se comunica.
 * Renderizar en https://structurizr.com/dsl
 */
workspace "FuelBridge - Ordering Service" "Componentes de fuelbridge-ordering-service" {

    model {
        fuelBridge = softwareSystem "FuelBridge" "Conecta empresas solicitantes con proveedores de combustible." {
            webApp = container "Web Application" "SPA para solicitantes y proveedores." "Angular" "Web"
            gateway = container "API Gateway" "Entrada única; enruta /api/v1/fuel-orders y /api/v1/fuel-requests a Ordering Service." "Spring Cloud Gateway"
            fulfillmentService = container "Fulfillment Service" "Saga de despacho: dispatch, receive y revert-dispatch del pedido." "Spring Boot 4, Java 26"
            paymentService = container "Payment Service" "Solicita mark-paid del pedido." "Spring Boot 4, Java 26"
            inventoryService = container "Inventory Service" "Productos de combustible y precios." "Spring Boot 4, Java 26"
            iamService = container "IAM Service" "Usuario de la empresa compradora." "Spring Boot 4, Java 26"
            notificationService = container "Notification Service" "Notificaciones in-app del comprador." "Spring Boot 4, Java 26"

            orderingService = container "Ordering Service" "Solicitudes y pedidos de combustible; outbox de eventos del pedido." "Spring Boot 4, Java 26" {
                securityFilter = component "BearerAuthorizationRequestFilter" "Valida localmente el JWT del usuario o de servicio con el secreto compartido." "Spring Security"
                ordersController = component "FuelOrdersController" "Crea, consulta y cambia el estado de los pedidos (confirm, cancel, dispatch, receive, mark-paid, revert-dispatch)." "Spring MVC REST Controller"
                requestsController = component "FuelRequestsController" "Crea, lista, acepta y rechaza solicitudes." "Spring MVC REST Controller"
                exceptionHandler = component "OrderingExceptionHandler" "409 para transiciones inválidas y 400 para datos incompletos." "RestControllerAdvice"
                commandService = component "FuelOrderCommandServiceImpl" "Aplica las transiciones del agregado FuelOrder." "Application Service"
                queryService = component "FuelOrderQueryServiceImpl" "Consultas por id, empresa compradora y proveedor." "Application Service"
                requestService = component "FuelRequestService" "Solicitudes; al aceptar crea el pedido con el precio vigente." "Application Service"
                orderRepository = component "FuelOrderRepositoryImpl" "Guarda el pedido y publica sus eventos de dominio en la misma transacción." "Spring Data JPA"
                outboxRecorder = component "FuelOrderOutboxRecorder" "Escribe cada evento en outbox_events (propagación MANDATORY)." "Spring EventListener"
                outboxRelay = component "OutboxRelay + OutboxRelayScheduler" "Entrega los eventos pendientes cada 2 s; reintenta con espera exponencial y marca FAILED tras 10 intentos." "Spring Scheduling"
                eventPublisher = component "NotificationServiceEventPublisher" "Adaptador del puerto IntegrationEventPublisher: notifica al comprador por HTTP con Idempotency-Key." "RestClient"
                catalogClient = component "InventoryServiceFuelProductCatalog" "Puerto FuelProductCatalog: producto y precio." "RestClient"
                usersClient = component "IamServiceCompanyUsers" "Puerto CompanyUsers: usuario de la empresa compradora." "RestClient"
                tokenIssuer = component "ServiceTokenIssuer" "JWT de servicio de corta duración (shared-kernel 1.1.0)." "fuelbridge-shared-kernel"
            }
            orderingDb = container "fuelbridge_ordering" "fuel_requests, fuel_orders y outbox_events." "MySQL" "Database"
        }

        webApp -> gateway "Consume la API REST" "JSON/HTTPS + JWT"
        gateway -> ordersController "Enruta /api/v1/fuel-orders" "REST"
        gateway -> requestsController "Enruta /api/v1/fuel-requests" "REST"
        fulfillmentService -> ordersController "GET pedido; POST dispatch, receive y revert-dispatch" "REST + JWT"
        paymentService -> ordersController "POST mark-paid" "REST + JWT"

        securityFilter -> ordersController "Autentica"
        securityFilter -> requestsController "Autentica"
        ordersController -> commandService "Usa"
        ordersController -> queryService "Usa"
        requestsController -> requestService "Usa"
        exceptionHandler -> ordersController "Traduce errores"
        commandService -> orderRepository "Guarda el pedido"
        requestService -> orderRepository "Crea el pedido al aceptar"
        commandService -> catalogClient "Obtiene el precio del producto"
        requestService -> catalogClient "Obtiene el producto"
        orderRepository -> outboxRecorder "Publica FuelOrderConfirmed, FuelOrderCancelled y FuelOrderDispatched"
        orderRepository -> orderingDb "Lee y escribe fuel_orders y fuel_requests" "JPA/JDBC"
        outboxRecorder -> orderingDb "Inserta en outbox_events" "JPA/JDBC"
        outboxRelay -> orderingDb "Lee eventos PENDING y actualiza su estado" "JPA/JDBC"
        outboxRelay -> eventPublisher "Entrega cada evento"
        eventPublisher -> usersClient "Busca el usuario del comprador"
        eventPublisher -> notificationService "POST /api/v1/notifications" "REST + JWT de servicio"
        catalogClient -> inventoryService "GET /api/v1/fuel-products/{id}" "REST + JWT de servicio"
        usersClient -> iamService "GET /api/v1/users/company/{companyId}" "REST + JWT de servicio"
        catalogClient -> tokenIssuer "Obtiene JWT de servicio"
        usersClient -> tokenIssuer "Obtiene JWT de servicio"
        eventPublisher -> tokenIssuer "Obtiene JWT de servicio"
    }

    views {
        component orderingService "OrderingService" {
            include *
            autolayout lr
            title "Ordering Service - Components (Sprint 4)"
        }

        styles {
            element "Container" {
                background #438dd5
                color #ffffff
            }
            element "Web" {
                shape WebBrowser
            }
            element "Database" {
                shape cylinder
                background #2e7d32
            }
            element "Component" {
                background #85bbf0
                color #000000
            }
        }
    }
}
