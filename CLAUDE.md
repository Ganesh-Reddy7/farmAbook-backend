
# FarmABook Backend - Project Instructions

## Technology Stack

- Java 17, Spring Boot 3.4.9, Maven, Lombok
- PostgreSQL 16 (`compose.yaml`), Spring Data JPA
- JWT authentication (jjwt), Caffeine cache, springdoc OpenAPI

## Commands

- Start database: `docker compose up -d postgres`
- Compile (no database needed): `mvn clean compile`
- Test: `mvn test` (`FarmAbookApplicationTests` needs Postgres running; the other tests do not)
- Single test: `mvn test -Dtest=ClassName#method`
- Run: `mvn spring-boot:run` (port 8080, Swagger at `/swagger-ui.html`)

## Module Structure

One Spring Boot application organised by feature. Base package: `com.farmabook.farmAbook`. Beans must be in it or below.

| Module | Contents |
|---|---|
| `common` | Config, security, exceptions, `ApiResponse` |
| `identity` | Users, roles, login, profile completion |
| `farmer` | Farmer profile, `FarmerAccessService` |
| `land` | Parcels, area conversion |
| `cultivation` | Crop cycles, investments, workers, crop returns, profit reports |
| `catalog` | Reference data: `location`, `crop` |
| `loan`, `tractor`, `ai` | One feature each |
| `legacy` | Old crops, returns and reports. Do not extend; to be retired |

- Each module has its own `controller`, `service`, `repository`, `entity`, `dto` and `enums` packages, as needed.
- Put new code in the module that owns the feature. Do not recreate top-level `controller` or `service` packages.
- `common` must not depend on feature modules. Do not add new circular dependencies between modules. `ModuleStructureTest` enforces both and lists the known exceptions.
- When one module must react to another, publish an event (see `FarmerCreatedEvent`) instead of calling back into it.

## Legacy vs New Code

- New pattern to copy: `ParcelService`, `InvestmentService`, `WorkerService`.
- Older style: the `legacy`, `loan` and `tractor` modules (Long IDs, client-sent `farmerId`).
- `Crop` is legacy; `CropMetaData` maps to table `crops`. New work uses `ParcelCropCycle`, `CropReturn` (not `ReturnEntry`) and `CultivationReportService` (not `ReportService`).
- The financial year is April to March. Use `FinancialYear`; do not hardcode the dates. The `legacy` module still uses May.

## Architecture

- Follow the existing layered architecture.
- Maintain separation between Controller, Service and Repository layers.
- Reuse existing DTOs, entities, services and utilities.
- Follow the module structure above.
- Do not introduce a new architecture without justification.

## Java Coding Standards

- Follow existing Java version and conventions.
- Use meaningful class and method names.
- Use constructor injection in new classes (many existing classes use `@Autowired` fields).
- Avoid unnecessary static methods.
- Keep methods focused and maintainable.
- Handle exceptions consistently.
- Avoid unnecessary code duplication.

## Spring Boot

- Follow existing controller and service patterns.
- Use appropriate validation annotations.
- Maintain consistent API response structures.
- Implement proper exception handling.
- Follow existing authentication and authorization rules.
- Avoid exposing JPA entities directly when DTOs are already used.

## PostgreSQL

- Understand existing tables and relationships.
- Follow existing entity mapping conventions.
- Use transactions appropriately.
- Avoid inefficient database queries.
- Check indexing and query performance where relevant.
- Never modify production data without approval.

## Database Migrations

- There is no migration tool, and `ddl-auto` is `validate`.
- Entity changes need matching SQL in `db/`, named `<date>-<change>.sql`. Show it to the user before applying it.
- Explain migration impact before applying changes.

## API Development

- Follow REST conventions used in this project.
- Get the user from `@AuthenticationPrincipal UUID userId` and check ownership in the service.
- Expose UUIDs in new endpoints, never Long IDs. `legacyFarmerId` in the login response is a temporary exception for legacy endpoints.
- Return `ApiResponse<T>` through `ApiResponseUtil` in new endpoints.
- Put `@Valid` on every `@RequestBody`.
- Throw `ResourceNotFoundException` for missing data; a plain `RuntimeException` returns 500.
- Use `BigDecimal` for new money fields and soft delete via `isActive`.
- Maintain backward compatibility.
- Handle HTTP status codes consistently.
- Document API changes.
- The app sends its language in `Accept-Language`. Use `CropNameService.displayName` for local crop names.

## Testing

- Follow existing JUnit and Mockito conventions.
- Add unit tests for new business logic.
- Add integration tests where appropriate.
- Run the relevant Maven or Gradle test commands.
- Verify compilation before reporting completion.

## Known Issues

Remove each entry once it is fixed.

- The JWT key is regenerated on restart; `jwt.secret` is unused.
- Crop, return, report, farmer and user endpoints do not check ownership. `loan` and `tractor` endpoints do; use `FarmerAccessService` the same way for the rest.
- `UserRepository` declares a UUID key, but `User`'s `@Id` is Long. Use `findByUserId`, not `findById`.

## Important Restrictions

- Never hardcode secrets.
- Never remove existing business logic without approval.
- Never introduce breaking API changes without explaining them.
- Never change database schema without explaining the impact.

