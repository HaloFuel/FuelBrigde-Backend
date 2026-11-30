package com.halofuel.fuelbridge.platform.equipment.interfaces.rest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import com.halofuel.fuelbridge.platform.equipment.application.commandservices.EquipmentCommandService;
import com.halofuel.fuelbridge.platform.equipment.application.queryservices.EquipmentQueryService;
import com.halofuel.fuelbridge.platform.equipment.domain.model.queries.GetAllEquipmentQuery;
import com.halofuel.fuelbridge.platform.equipment.domain.model.queries.GetEquipmentByCompanyIdQuery;
import com.halofuel.fuelbridge.platform.equipment.domain.model.queries.GetEquipmentByIdQuery;
import com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.CreateEquipmentResource;
import com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.EquipmentResource;
import com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.FavoriteProviderResource;
import com.halofuel.fuelbridge.platform.equipment.domain.model.commands.DeleteEquipmentCommand;
import com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.ReceiveFuelResource;
import com.halofuel.fuelbridge.platform.equipment.interfaces.rest.transform.ReceiveFuelCommandFromResourceAssembler;
import com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.UpdateEquipmentResource;
import com.halofuel.fuelbridge.platform.equipment.interfaces.rest.transform.CreateEquipmentCommandFromResourceAssembler;
import com.halofuel.fuelbridge.platform.equipment.interfaces.rest.transform.EquipmentResourceFromEntityAssembler;
import com.halofuel.fuelbridge.platform.equipment.interfaces.rest.transform.UpdateEquipmentCommandFromResourceAssembler;
import com.halofuel.fuelbridge.platform.shared.interfaces.rest.transform.ResponseEntityAssembler;
import com.halofuel.fuelbridge.platform.equipment.domain.repositories.EquipmentRepository;
import com.halofuel.fuelbridge.platform.equipment.application.outboundservices.ProviderDirectory;
import com.halofuel.fuelbridge.platform.shared.application.result.ApplicationError;
import com.halofuel.fuelbridge.platform.shared.interfaces.rest.transform.ErrorResponseAssembler;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(value = "/api/v1/equipment", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Equipment", description = "Equipment management endpoints")
public class EquipmentController {

    private final EquipmentCommandService equipmentCommandService;
    private final EquipmentQueryService equipmentQueryService;
    private final EquipmentRepository equipmentRepository;
    private final ProviderDirectory providerDirectory;

    public EquipmentController(EquipmentCommandService equipmentCommandService,
                               EquipmentQueryService equipmentQueryService,
                               EquipmentRepository equipmentRepository,
                               ProviderDirectory providerDirectory) {
        this.equipmentCommandService = equipmentCommandService;
        this.equipmentQueryService = equipmentQueryService;
        this.equipmentRepository = equipmentRepository;
        this.providerDirectory = providerDirectory;
    }

    @Operation(
        summary = "Asignar proveedor favorito",
        description = "Asocia un proveedor favorito al equipo identificado y devuelve el equipo actualizado.",
        security = { @SecurityRequirement(name = "bearerAuth") },
        parameters = {
            @Parameter(name = "equipmentId", in = ParameterIn.PATH, required = true, description = "Identificador del equipo.", example = "305")
        },
        requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true, description = "Datos necesarios para asignar proveedor favorito.",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.FavoriteProviderResource.class),
                examples = { @ExampleObject(name = "principal", value = "{\"providerId\":202}") }))
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Operación completada correctamente.", content = @Content(mediaType = "application/json", schema = @Schema(implementation = com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.EquipmentResource.class), examples = @ExampleObject(name = "respuesta", value = "{\"id\":305,\"name\":\"Excavadora Caterpillar 320\",\"equipmentType\":\"EXCAVATOR\",\"licensePlate\":\"EQ-320-LIM\",\"fuelType\":\"DIESEL\",\"tankCapacity\":400,\"currentLevel\":80,\"location\":\"Obra Villa El Salvador, Lima\",\"status\":\"ACTIVE\",\"autoRefill\":true,\"refillThreshold\":25,\"lastRefillDate\":\"2026-10-08\",\"companyId\":101,\"favoriteProviderId\":202}"))),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida: revisar identificadores, campos o valores indicados en el cuerpo o los parámetros.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "error", summary = "Solicitud inválida para asignar proveedor favorito", description = "Ejemplo de error con la estructura ErrorResource (code, message, details).", value = "{\"code\":\"VALIDATION_ERROR\",\"message\":\"Solicitud inválida para asignar proveedor favorito\",\"details\":\"El equipo Excavadora CAT 320 debe incluir los datos obligatorios y pertenecer a la empresa compradora.\"}"))),
        @ApiResponse(responseCode = "401", description = "JWT ausente, inválido o expirado: 401 sin cuerpo de respuesta; el despacho a /error vuelve a pasar por la seguridad actual.", content = @Content),
        @ApiResponse(responseCode = "403", description = "Origen CORS rechazado: devuelve el texto literal Invalid CORS request sin cabecera Content-Type. Un rechazo de autorización de Spring Security puede no incluir cuerpo.", content = @Content(mediaType = "*/*", schema = @Schema(type = "string"), examples = @ExampleObject(name = "corsRechazado", description = "Texto literal devuelto por el procesador CORS; la respuesta no incluye Content-Type.", value = "Invalid CORS request"))),
        @ApiResponse(responseCode = "404", description = "El equipo o el proveedor no existen.", content = @Content(mediaType = "application/json", examples = { @ExampleObject(name = "equipo", summary = "Equipo no encontrado", value = "{\"code\":\"EQUIPMENT_NOT_FOUND\",\"message\":\"Equipment not found: 305\"}"), @ExampleObject(name = "proveedor", summary = "Proveedor no encontrado", value = "{\"code\":\"PROVIDER_NOT_FOUND\",\"message\":\"Provider not found: 999\"}") })),
        @ApiResponse(responseCode = "502", description = "No se pudo consultar a Identity & Access para verificar el proveedor.", content = @Content),
        @ApiResponse(responseCode = "500", description = "Error al procesar la solicitud o acceder a la persistencia; puede incluir una transición de estado no permitida.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "error", summary = "No se pudo completar la operación: asignar proveedor favorito", description = "Ejemplo de error con la estructura ErrorResource (code, message, details).", value = "{\"code\":\"UNEXPECTED_ERROR\",\"message\":\"No se pudo completar la operación: asignar proveedor favorito\",\"details\":\"Ocurrió un error al procesar los datos de equipo en FuelBridge.\"}")))
    })
    @PostMapping("/{equipmentId}/favorite-provider")
    public ResponseEntity<?> assignFavoriteProvider(
            @PathVariable Long equipmentId, @RequestBody FavoriteProviderResource resource) {
        if (resource.providerId() == null) {
            return ErrorResponseAssembler.toErrorResponseFromApplicationError(
                    ApplicationError.validationError("providerId", "A provider must be indicated"));
        }
        var equipment = equipmentRepository.findById(equipmentId);
        if (equipment.isEmpty()) {
            return ErrorResponseAssembler.toErrorResponseFromApplicationError(
                    ApplicationError.notFound("Equipment", String.valueOf(equipmentId)));
        }
        if (!providerDirectory.providerExists(resource.providerId())) {
            return ErrorResponseAssembler.toErrorResponseFromApplicationError(
                    ApplicationError.notFound("Provider", String.valueOf(resource.providerId())));
        }
        equipment.get().assignFavoriteProvider(resource.providerId());
        var saved = equipmentRepository.save(equipment.get());
        return ResponseEntity.ok(EquipmentResourceFromEntityAssembler.toResourceFromEntity(saved));
    }

    @Operation(
        summary = "Registrar equipo",
        description = "Registra un equipo de la empresa compradora con su combustible, capacidad de tanque y configuración de recarga.",
        security = { @SecurityRequirement(name = "bearerAuth") },
        requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true, description = "Datos necesarios para registrar equipo.",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.CreateEquipmentResource.class),
                examples = { @ExampleObject(name = "principal", value = "{\"name\":\"Excavadora Caterpillar 320\",\"equipmentType\":\"EXCAVATOR\",\"licensePlate\":\"EQ-320-LIM\",\"fuelType\":\"DIESEL\",\"tankCapacity\":400,\"currentLevel\":80,\"location\":\"Obra Villa El Salvador, Lima\",\"status\":\"ACTIVE\",\"autoRefill\":true,\"refillThreshold\":25,\"lastRefillDate\":\"2026-10-08\",\"companyId\":101,\"favoriteProviderId\":202}") }))
    )
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Registro creado correctamente.", content = @Content(mediaType = "application/json", schema = @Schema(implementation = com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.EquipmentResource.class), examples = @ExampleObject(name = "respuesta", value = "{\"id\":305,\"name\":\"Excavadora Caterpillar 320\",\"equipmentType\":\"EXCAVATOR\",\"licensePlate\":\"EQ-320-LIM\",\"fuelType\":\"DIESEL\",\"tankCapacity\":400,\"currentLevel\":80,\"location\":\"Obra Villa El Salvador, Lima\",\"status\":\"ACTIVE\",\"autoRefill\":true,\"refillThreshold\":25,\"lastRefillDate\":\"2026-10-08\",\"companyId\":101,\"favoriteProviderId\":202}"))),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida: revisar identificadores, campos o valores indicados en el cuerpo o los parámetros.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "error", summary = "Solicitud inválida para registrar equipo", description = "Ejemplo de error con la estructura ErrorResource (code, message, details).", value = "{\"code\":\"VALIDATION_ERROR\",\"message\":\"Solicitud inválida para registrar equipo\",\"details\":\"El equipo Excavadora CAT 320 debe incluir los datos obligatorios y pertenecer a la empresa compradora.\"}"))),
        @ApiResponse(responseCode = "401", description = "JWT ausente, inválido o expirado: 401 sin cuerpo de respuesta; el despacho a /error vuelve a pasar por la seguridad actual.", content = @Content),
        @ApiResponse(responseCode = "403", description = "Origen CORS rechazado: devuelve el texto literal Invalid CORS request sin cabecera Content-Type. Un rechazo de autorización de Spring Security puede no incluir cuerpo.", content = @Content(mediaType = "*/*", schema = @Schema(type = "string"), examples = @ExampleObject(name = "corsRechazado", description = "Texto literal devuelto por el procesador CORS; la respuesta no incluye Content-Type.", value = "Invalid CORS request"))),
        @ApiResponse(responseCode = "500", description = "Error al procesar la solicitud o acceder a la persistencia; puede incluir una transición de estado no permitida.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "error", summary = "No se pudo completar la operación: registrar equipo", description = "Ejemplo de error con la estructura ErrorResource (code, message, details).", value = "{\"code\":\"UNEXPECTED_ERROR\",\"message\":\"No se pudo completar la operación: registrar equipo\",\"details\":\"Ocurrió un error al procesar los datos de equipo en FuelBridge.\"}")))
    })
    @PostMapping
    public ResponseEntity<?> createEquipment(@RequestBody CreateEquipmentResource resource) {
        var command = CreateEquipmentCommandFromResourceAssembler.toCommandFromResource(resource);
        var result = equipmentCommandService.handle(command);
        return ResponseEntityAssembler.toResponseEntityFromResult(
                result,
                EquipmentResourceFromEntityAssembler::toResourceFromEntity,
                HttpStatus.CREATED);
    }

    @Operation(
        summary = "Actualizar equipo",
        description = "Actualiza los datos del equipo existente sin cambiar su empresa propietaria.",
        security = { @SecurityRequirement(name = "bearerAuth") },
        parameters = {
            @Parameter(name = "equipmentId", in = ParameterIn.PATH, required = true, description = "Identificador del equipo.", example = "305")
        },
        requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true, description = "Datos necesarios para actualizar equipo.",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.UpdateEquipmentResource.class),
                examples = { @ExampleObject(name = "principal", value = "{\"name\":\"Excavadora Caterpillar 320\",\"equipmentType\":\"EXCAVATOR\",\"licensePlate\":\"EQ-320-LIM\",\"fuelType\":\"DIESEL\",\"tankCapacity\":400,\"currentLevel\":80,\"location\":\"Obra Villa El Salvador, Lima\",\"status\":\"ACTIVE\",\"autoRefill\":true,\"refillThreshold\":25,\"lastRefillDate\":\"2026-10-08\",\"favoriteProviderId\":202}") }))
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Operación completada correctamente.", content = @Content(mediaType = "application/json", schema = @Schema(implementation = com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.EquipmentResource.class), examples = @ExampleObject(name = "respuesta", value = "{\"id\":305,\"name\":\"Excavadora Caterpillar 320\",\"equipmentType\":\"EXCAVATOR\",\"licensePlate\":\"EQ-320-LIM\",\"fuelType\":\"DIESEL\",\"tankCapacity\":400,\"currentLevel\":320,\"location\":\"Obra Villa El Salvador, Lima\",\"status\":\"ACTIVE\",\"autoRefill\":true,\"refillThreshold\":25,\"lastRefillDate\":\"2026-10-08\",\"companyId\":101,\"favoriteProviderId\":202}"))),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida: revisar identificadores, campos o valores indicados en el cuerpo o los parámetros.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "error", summary = "Solicitud inválida para actualizar equipo", description = "Ejemplo de error con la estructura ErrorResource (code, message, details).", value = "{\"code\":\"VALIDATION_ERROR\",\"message\":\"Solicitud inválida para actualizar equipo\",\"details\":\"El equipo Excavadora CAT 320 debe incluir los datos obligatorios y pertenecer a la empresa compradora.\"}"))),
        @ApiResponse(responseCode = "401", description = "JWT ausente, inválido o expirado: 401 sin cuerpo de respuesta; el despacho a /error vuelve a pasar por la seguridad actual.", content = @Content),
        @ApiResponse(responseCode = "403", description = "Origen CORS rechazado: devuelve el texto literal Invalid CORS request sin cabecera Content-Type. Un rechazo de autorización de Spring Security puede no incluir cuerpo.", content = @Content(mediaType = "*/*", schema = @Schema(type = "string"), examples = @ExampleObject(name = "corsRechazado", description = "Texto literal devuelto por el procesador CORS; la respuesta no incluye Content-Type.", value = "Invalid CORS request"))),
        @ApiResponse(responseCode = "404", description = "No se encontró el recurso solicitado o una dependencia identificada por la operación.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "error", summary = "Equipo no encontrado", description = "Ejemplo de error con la estructura ErrorResource (code, message, details).", value = "{\"code\":\"EQUIPMENT_NOT_FOUND\",\"message\":\"Equipo no encontrado\",\"details\":\"No existe equipo con identificador 305.\"}"))),
        @ApiResponse(responseCode = "500", description = "Error al procesar la solicitud o acceder a la persistencia; puede incluir una transición de estado no permitida.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "error", summary = "No se pudo completar la operación: actualizar equipo", description = "Ejemplo de error con la estructura ErrorResource (code, message, details).", value = "{\"code\":\"UNEXPECTED_ERROR\",\"message\":\"No se pudo completar la operación: actualizar equipo\",\"details\":\"Ocurrió un error al procesar los datos de equipo en FuelBridge.\"}")))
    })
    @PostMapping("/{equipmentId}/update")
    public ResponseEntity<?> updateEquipment(@PathVariable Long equipmentId,
                                             @RequestBody UpdateEquipmentResource resource) {
        var command = UpdateEquipmentCommandFromResourceAssembler.toCommandFromResource(equipmentId, resource);
        var result = equipmentCommandService.handle(command);
        return ResponseEntityAssembler.toResponseEntityFromResult(
                result,
                EquipmentResourceFromEntityAssembler::toResourceFromEntity,
                HttpStatus.OK);
    }

    @Operation(
        summary = "Listar equipos",
        description = "Devuelve todos los equipos registrados. La lista está vacía cuando no hay equipos.",
        security = { @SecurityRequirement(name = "bearerAuth") }
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Operación completada correctamente.", content = @Content(mediaType = "application/json", array = @ArraySchema(schema = @Schema(implementation = com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.EquipmentResource.class)), examples = @ExampleObject(name = "respuesta", value = "[{\"id\":305,\"name\":\"Excavadora Caterpillar 320\",\"equipmentType\":\"EXCAVATOR\",\"licensePlate\":\"EQ-320-LIM\",\"fuelType\":\"DIESEL\",\"tankCapacity\":400,\"currentLevel\":80,\"location\":\"Obra Villa El Salvador, Lima\",\"status\":\"ACTIVE\",\"autoRefill\":true,\"refillThreshold\":25,\"lastRefillDate\":\"2026-10-08\",\"companyId\":101,\"favoriteProviderId\":202}]"))),
        @ApiResponse(responseCode = "401", description = "JWT ausente, inválido o expirado: 401 sin cuerpo de respuesta; el despacho a /error vuelve a pasar por la seguridad actual.", content = @Content),
        @ApiResponse(responseCode = "403", description = "Origen CORS rechazado: devuelve el texto literal Invalid CORS request sin cabecera Content-Type. Un rechazo de autorización de Spring Security puede no incluir cuerpo.", content = @Content(mediaType = "*/*", schema = @Schema(type = "string"), examples = @ExampleObject(name = "corsRechazado", description = "Texto literal devuelto por el procesador CORS; la respuesta no incluye Content-Type.", value = "Invalid CORS request"))),
        @ApiResponse(responseCode = "500", description = "Error al procesar la solicitud o acceder a la persistencia; puede incluir una transición de estado no permitida.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "error", summary = "No se pudo completar la operación: listar equipos", description = "Ejemplo de error con la estructura ErrorResource (code, message, details).", value = "{\"code\":\"UNEXPECTED_ERROR\",\"message\":\"No se pudo completar la operación: listar equipos\",\"details\":\"Ocurrió un error al procesar los datos de equipo en FuelBridge.\"}")))
    })
    @GetMapping
    public ResponseEntity<List<EquipmentResource>> getAllEquipment() {
        var equipment = equipmentQueryService.handle(new GetAllEquipmentQuery());
        var resources = equipment.stream().map(EquipmentResourceFromEntityAssembler::toResourceFromEntity).toList();
        return new ResponseEntity<>(resources, HttpStatus.OK);
    }

    @Operation(
        summary = "Consultar equipo",
        description = "Devuelve el equipo identificado, incluida su configuración de recarga automática y proveedor favorito.",
        security = { @SecurityRequirement(name = "bearerAuth") },
        parameters = {
            @Parameter(name = "equipmentId", in = ParameterIn.PATH, required = true, description = "Identificador del equipo.", example = "305")
        }
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Operación completada correctamente.", content = @Content(mediaType = "application/json", schema = @Schema(implementation = com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.EquipmentResource.class), examples = @ExampleObject(name = "respuesta", value = "{\"id\":305,\"name\":\"Excavadora Caterpillar 320\",\"equipmentType\":\"EXCAVATOR\",\"licensePlate\":\"EQ-320-LIM\",\"fuelType\":\"DIESEL\",\"tankCapacity\":400,\"currentLevel\":80,\"location\":\"Obra Villa El Salvador, Lima\",\"status\":\"ACTIVE\",\"autoRefill\":true,\"refillThreshold\":25,\"lastRefillDate\":\"2026-10-08\",\"companyId\":101,\"favoriteProviderId\":202}"))),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida: revisar identificadores, campos o valores indicados en el cuerpo o los parámetros.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "error", summary = "Solicitud inválida para consultar equipo", description = "Ejemplo de error con la estructura ErrorResource (code, message, details).", value = "{\"code\":\"VALIDATION_ERROR\",\"message\":\"Solicitud inválida para consultar equipo\",\"details\":\"El parámetro equipmentId=abc no es un identificador numérico válido de equipo.\"}"))),
        @ApiResponse(responseCode = "401", description = "JWT ausente, inválido o expirado: 401 sin cuerpo de respuesta; el despacho a /error vuelve a pasar por la seguridad actual.", content = @Content),
        @ApiResponse(responseCode = "403", description = "Origen CORS rechazado: devuelve el texto literal Invalid CORS request sin cabecera Content-Type. Un rechazo de autorización de Spring Security puede no incluir cuerpo.", content = @Content(mediaType = "*/*", schema = @Schema(type = "string"), examples = @ExampleObject(name = "corsRechazado", description = "Texto literal devuelto por el procesador CORS; la respuesta no incluye Content-Type.", value = "Invalid CORS request"))),
        @ApiResponse(responseCode = "404", description = "Recurso no encontrado: sin cuerpo de respuesta.", content = @Content),
        @ApiResponse(responseCode = "500", description = "Error al procesar la solicitud o acceder a la persistencia; puede incluir una transición de estado no permitida.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "error", summary = "No se pudo completar la operación: consultar equipo", description = "Ejemplo de error con la estructura ErrorResource (code, message, details).", value = "{\"code\":\"UNEXPECTED_ERROR\",\"message\":\"No se pudo completar la operación: consultar equipo\",\"details\":\"Ocurrió un error al procesar los datos de equipo en FuelBridge.\"}")))
    })
    @GetMapping("/{equipmentId}")
    public ResponseEntity<EquipmentResource> getEquipmentById(@PathVariable Long equipmentId) {
        var result = equipmentQueryService.handle(new GetEquipmentByIdQuery(equipmentId));
        return result.map(e -> new ResponseEntity<>(
                        EquipmentResourceFromEntityAssembler.toResourceFromEntity(e), HttpStatus.OK))
                .orElse(new ResponseEntity<>(HttpStatus.NOT_FOUND));
    }

    @Operation(
        summary = "Listar equipos de una empresa",
        description = "Devuelve los equipos de la empresa compradora indicada; devuelve una lista vacía si no tiene equipos.",
        security = { @SecurityRequirement(name = "bearerAuth") },
        parameters = {
            @Parameter(name = "companyId", in = ParameterIn.PATH, required = true, description = "Identificador de la empresa compradora.", example = "101")
        }
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Operación completada correctamente.", content = @Content(mediaType = "application/json", array = @ArraySchema(schema = @Schema(implementation = com.halofuel.fuelbridge.platform.equipment.interfaces.rest.resources.EquipmentResource.class)), examples = @ExampleObject(name = "respuesta", value = "[{\"id\":305,\"name\":\"Excavadora Caterpillar 320\",\"equipmentType\":\"EXCAVATOR\",\"licensePlate\":\"EQ-320-LIM\",\"fuelType\":\"DIESEL\",\"tankCapacity\":400,\"currentLevel\":80,\"location\":\"Obra Villa El Salvador, Lima\",\"status\":\"ACTIVE\",\"autoRefill\":true,\"refillThreshold\":25,\"lastRefillDate\":\"2026-10-08\",\"companyId\":101,\"favoriteProviderId\":202}]"))),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida: revisar identificadores, campos o valores indicados en el cuerpo o los parámetros.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "error", summary = "Solicitud inválida para listar equipos de una empresa", description = "Ejemplo de error con la estructura ErrorResource (code, message, details).", value = "{\"code\":\"VALIDATION_ERROR\",\"message\":\"Solicitud inválida para listar equipos de una empresa\",\"details\":\"El parámetro companyId=abc no es un identificador numérico válido de equipo.\"}"))),
        @ApiResponse(responseCode = "401", description = "JWT ausente, inválido o expirado: 401 sin cuerpo de respuesta; el despacho a /error vuelve a pasar por la seguridad actual.", content = @Content),
        @ApiResponse(responseCode = "403", description = "Origen CORS rechazado: devuelve el texto literal Invalid CORS request sin cabecera Content-Type. Un rechazo de autorización de Spring Security puede no incluir cuerpo.", content = @Content(mediaType = "*/*", schema = @Schema(type = "string"), examples = @ExampleObject(name = "corsRechazado", description = "Texto literal devuelto por el procesador CORS; la respuesta no incluye Content-Type.", value = "Invalid CORS request"))),
        @ApiResponse(responseCode = "500", description = "Error al procesar la solicitud o acceder a la persistencia; puede incluir una transición de estado no permitida.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "error", summary = "No se pudo completar la operación: listar equipos de una empresa", description = "Ejemplo de error con la estructura ErrorResource (code, message, details).", value = "{\"code\":\"UNEXPECTED_ERROR\",\"message\":\"No se pudo completar la operación: listar equipos de una empresa\",\"details\":\"Ocurrió un error al procesar los datos de equipo en FuelBridge.\"}")))
    })
    @GetMapping("/company/{companyId}")
    public ResponseEntity<List<EquipmentResource>> getEquipmentByCompany(@PathVariable Long companyId) {
        var equipment = equipmentQueryService.handle(new GetEquipmentByCompanyIdQuery(companyId));
        var resources = equipment.stream().map(EquipmentResourceFromEntityAssembler::toResourceFromEntity).toList();
        return new ResponseEntity<>(resources, HttpStatus.OK);
    }

    @Operation(
        summary = "Registrar recepción de combustible",
        description = "Suma al nivel actual del equipo los litros entregados, sin superar la capacidad del tanque. Fulfillment invoca este endpoint al completar una entrega asociada al equipo.",
        security = { @SecurityRequirement(name = "bearerAuth") },
        parameters = {
            @Parameter(name = "equipmentId", in = ParameterIn.PATH, required = true, description = "Identificador del equipo.", example = "305")
        },
        requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true, description = "Litros entregados al equipo; deben ser mayores que cero.",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ReceiveFuelResource.class),
                examples = { @ExampleObject(name = "principal", value = "{\"quantity\":240}") }))
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Nivel de combustible actualizado.", content = @Content(mediaType = "application/json", schema = @Schema(implementation = EquipmentResource.class), examples = @ExampleObject(name = "respuesta", value = "{\"id\":305,\"name\":\"Excavadora Caterpillar 320\",\"equipmentType\":\"EXCAVATOR\",\"licensePlate\":\"EQ-320-LIM\",\"fuelType\":\"DIESEL\",\"tankCapacity\":400,\"currentLevel\":320,\"location\":\"Obra Villa El Salvador, Lima\",\"status\":\"ACTIVE\",\"autoRefill\":true,\"refillThreshold\":25,\"lastRefillDate\":\"2026-10-08\",\"companyId\":101,\"favoriteProviderId\":202}"))),
        @ApiResponse(responseCode = "400", description = "Cantidad ausente, no numérica o menor o igual a cero.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "cantidadInvalida", description = "Estructura ErrorResource (code, message, details).", value = "{\"code\":\"VALIDATION_ERROR\",\"message\":\"Validation failed: quantity\",\"details\":\"Received fuel quantity must be greater than zero\"}"))),
        @ApiResponse(responseCode = "401", description = "JWT ausente, inválido o expirado: 401 sin cuerpo de respuesta.", content = @Content),
        @ApiResponse(responseCode = "404", description = "No existe el equipo indicado.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "equipoNoEncontrado", description = "Estructura ErrorResource (code, message, details).", value = "{\"code\":\"EQUIPMENT_NOT_FOUND\",\"message\":\"Equipment not found: 305\",\"details\":null}")))
    })
    @PostMapping("/{equipmentId}/fuel-receipts")
    public ResponseEntity<?> receiveFuel(@PathVariable Long equipmentId, @RequestBody ReceiveFuelResource resource) {
        var command = ReceiveFuelCommandFromResourceAssembler.toCommandFromResource(equipmentId, resource);
        var result = equipmentCommandService.handle(command);
        return ResponseEntityAssembler.toResponseEntityFromResult(
                result,
                EquipmentResourceFromEntityAssembler::toResourceFromEntity,
                HttpStatus.OK);
    }

    @Operation(
        summary = "Eliminar equipo",
        description = "Elimina el equipo identificado. Antes de eliminarlo consulta a Ordering los pedidos de la empresa: si algún pedido no cerrado (distinto de PAID, DELIVERED o CANCELLED) referencia el equipo, responde 409. Los pedidos cerrados conservan su equipmentId como dato histórico.",
        security = { @SecurityRequirement(name = "bearerAuth") },
        parameters = {
            @Parameter(name = "equipmentId", in = ParameterIn.PATH, required = true, description = "Identificador del equipo.", example = "305")
        }
    )
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Equipo eliminado; sin cuerpo de respuesta.", content = @Content),
        @ApiResponse(responseCode = "401", description = "JWT ausente, inválido o expirado: 401 sin cuerpo de respuesta.", content = @Content),
        @ApiResponse(responseCode = "404", description = "No existe el equipo indicado.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "equipoNoEncontrado", description = "Estructura ErrorResource (code, message, details).", value = "{\"code\":\"EQUIPMENT_NOT_FOUND\",\"message\":\"Equipment not found: 305\",\"details\":null}"))),
        @ApiResponse(responseCode = "409", description = "El equipo tiene pedidos activos en Ordering y no puede eliminarse.", content = @Content(mediaType = "application/json", examples = @ExampleObject(name = "equipoConPedidosActivos", description = "Estructura ErrorResource (code, message, details).", value = "{\"code\":\"EQUIPMENT_CONFLICT\",\"message\":\"Conflict with Equipment\",\"details\":\"Equipment 305 has active fuel orders and cannot be deleted\"}"))),
        @ApiResponse(responseCode = "502", description = "No se pudo consultar a Ordering para verificar los pedidos del equipo; el equipo no se elimina.", content = @Content)
    })
    @DeleteMapping("/{equipmentId}")
    public ResponseEntity<?> deleteEquipment(@PathVariable Long equipmentId) {
        var result = equipmentCommandService.handle(new DeleteEquipmentCommand(equipmentId));
        return ResponseEntityAssembler.toResponseEntityFromResult(
                result,
                ignored -> null,
                HttpStatus.NO_CONTENT);
    }
}
