
# FarmABook Backend - Project Instructions

## Technology Stack

- Java 17, Spring Boot 3.4.9, Maven, Lombok
- PostgreSQL 16 (`compose.yaml`), Spring Data JPA
- JWT authentication (jjwt), Caffeine cache, springdoc OpenAPI

## Commands

- Start database: `docker compose up -d postgres`
- Compile (no database needed): `mvn clean compile`
- Test: `mvn test` (`FarmAbookApplicationTests`, `MarketFlowTest`, `MandiFlowTest`, `CropTrendFlowTest`, `TractorEquipmentFlowTest`, `TractorFuelFlowTest`, `TractorBookingFlowTest`, `MachineOfferFlowTest`, `ServiceBookingFlowTest`, `ExchangeFlowTest`, `LivestockFlowTest`, `StorageFlowTest`, `ShopFlowTest`, `WeatherFlowTest` and `NewsFlowTest` need Postgres running with all files in `db/` applied; the other tests do not)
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
| `market` | E-Market: listings, offers, samples, orders, payments, disputes, admin |
| `mandi` | Daily mandi prices: feed import, overview, trend, followed commodities |
| `trends` | Crop Trends: what is sown around a farmer, and how it sells |
| `booking` | Services: farmers book drones, tractors, JCBs and more at providers nearby |
| `exchange` | Rent & Buy: farmers rent out and sell things to each other |
| `livestock` | Cows, buffaloes, oxen, goats, hens and more: for sale, and what people want to buy |
| `storage` | Cold storages and warehouses: space for months, the farmer brings the goods |
| `shop` | Agri input shops: seeds, fertilizers, pesticides, tools, tractors and more |
| `loan`, `tractor` | One feature each |
| `weather` | Forecast of a place and what it means for farm work |
| `news` | Farming news of publishers' feeds, sorted by topic and crop |
| `ai` | "Ask Agrivo": farmers ask about their own records |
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

## E-Market

- Quantities are in quintals, prices in rupees per quintal.
- `OrderPlacementService` creates orders, `OrderFlowService` moves them. Every step locks the order row first and checks its status; keep it that way. Lock listings only through `MarketListingRepository.lockAll`.
- Ordering takes the quantity off the listing at once; declined, cancelled and expired items put it back.
- The lists `/orders`, `/offers`, `/samples` and `/listings/mine` take an optional `status` (one or more, separated by commas). Without it they send everything.
- `QUALITY_INSPECTOR` may only use the inspection endpoints of `/api/market/admin`; the rest needs `ADMIN`. Staff roles (`Role.STAFF`) are given in the database and must never be selectable.
- `market_inspections` keeps every finished inspection as it was that day. A listing only has the result for its present quality; when that changes its report photo becomes `PAST_INSPECTION` and is not deleted.
- Addresses of buyers are one text that ends with the pincode; `FullAddress.require` checks it before it is saved or used.
- Normally the buyer collects the crop (`schedule-pickup`). A farmer can bring it instead: `POST /orders/{id}/transport` books a vehicle of the services for the own items of a paid order (`OrderTransportService`). Once the driver agreed (`MarketOrderItem.hasTransport`), the farmer hands over without a planned pickup. The buyer only gets status and day. `market` depends on `booking`, never the other way round; it hears of changes through `BookingChangedEvent`.
- Payment is manual: buyers pay to `MARKET_UPI_ID`, an admin confirms, and payouts are marked as paid by an admin.
- Refuse a step with `BusinessRuleException` (409). Its message is translated in the app (`api_error_text.dart`), so change both together.

## Mandi

- `MandiImportJob` loads the AGMARKNET prices of the day from data.gov.in. Needs `DATA_GOV_API_KEY`, from the environment or from `local.properties` in the project folder (ignored by git, also for `MARKET_UPI_ID`); never log the address, it contains the key. The feed has only the current day, so the history grows from the first import.
- Prices are in `mandi_daily_prices`. `mandi_items` is a commodity with its variety and grade; `item_no` and `market_no` are short numbers to save space and never leave the database, the API uses UUIDs. `mandi_prices` is the old table and is no longer read.
- `GET /api/mandi/changes?period=DAY|WEEK|MONTH` lists what rose and fell (`PricePeriod`). A change counts only markets that have a price before, for its percent too, and at least three of them unless a district is chosen; the app has the same rule for its short line. Without enough history it answers with `availableOn`.
- `mandi_farm_crops` says which other crops a farmer can have sown to get a price (the app shows them under "My crops"). Crops named like the `crop_id` need no row.
- Give a `mandi_commodities` row a `crop_id` only when its price is for the crop as farmers sell it (not milled rice, dal or dry chilli): the E-Market suggests prices from it through `PriceReference`.

## Crop Trends (`trends`)

- `GET /api/trends/crops` lists the crops sown at a place of the farmer (`AreaLevel`), `GET /api/trends/crops/{cropId}` shows one crop at all of them. The place is that of the largest land, else of the profile.
- `source=AGRIVO` counts the crop cycles at every request, nothing is stored. To protect farmers a place needs at least 5 and a crop at least 3 of them; never send figures below that.
- `source=GOVERNMENT` reads `government_crop_areas` (districts and larger, acres), always its newest year. It is empty until the ministry allows the use of its figures; a loader and a list of its crop names are still to be written. Never add the two sources together.
- `crops` has some crops several times, so count and look up prices by `crop_name`, not by ID.
- `DemandRules` works out the demand from the mandi price (`CropPriceTrends`), the MSP and the share of the year before. Much more sown than last year lowers it. It sends reasons, the app writes the sentences. Change its limits only together with `DemandRulesTest`.
- `trends` depends on `mandi`, never the other way round.

## Weather

- `GET /api/weather` gives the forecast with advice for where the farmer lives, or for a `subDistrictId` or `districtId`. They are two parameters because many districts have the same UUID as a mandal.
- `WeatherFeedClient` asks open-meteo.com. It is free only for non-commercial use (below 10,000 calls a day); with a paid plan set `WEATHER_URL` and `WEATHER_API_KEY`. The licence (CC BY 4.0) needs the source line in the app.
- Only a position rounded to 0.05 degrees leaves the backend, never who asks. Never log the address. `ForecastStore` keeps a forecast for an hour, shared by neighbours, and uses it for up to 12 hours while the source is down.
- `GET /api/weather/heavy-rain` is public, because phones ask every 3 hours in the background, also when the login is over. It gives nothing about users, and loads forecasts only for places with farmers; keep both.
- The advice are fixed rules in `FarmAdvisor`, no AI. Change its limits only together with `FarmAdvisorTest`.
- `GET /api/weather/work` tells at which times of the next 10 days the weather disturbs a work of the services at a PIN code. `service_works.weather_rule` says which rule a work follows (`WeatherRule`), null for none; `WorkAdvisor` has the limits and uses those of `FarmAdvisor` for spraying, harvest and field work. It is only advice, so `booking` must never refuse something because of it. `weather` depends on `booking`, never the other way round.
- `BookingWeatherJob` looks every hour at the bookings of the next 5 days and tells both sides when the weather got worse than they know (`ServiceEventType.WEATHER`, the kind in `detail`). `booking_weather` keeps the worst weather known for a booking, so nobody is told twice, and not about what was seen while booking. These notices are no steps of a booking: read its history with `ServiceEventRepository.findSteps`, and no `BookingChangedEvent` is sent.
- Positions of `districts` and `sub_districts` come from GeoNames. A mandal without one uses its district.

## News

- `NewsImportJob` reads the RSS feeds in `news_sources` every hour (`NEWS_ENABLED=false` stops it). Tests must set `news.feed.enabled=false`, so that they never ask real publishers.
- Store and show only headline, publisher, time and link, never the text or pictures of an article: the rights are the publisher's. The summary of a feed is only read for sorting.
- `news_sources.terms` says what a publisher allows. Most are for non-commercial use or not confirmed; when Agrivo earns money, switch those off (`enabled`) unless they agreed. A new source needs its terms too.
- `NewsSorter` sorts with the word lists in `resources/news/words.txt`, no AI. General feeds (`farming_only = false`) keep only farming news. Change the words together with `NewsSorterTest`.
- News is deleted after 30 days, unless somebody saved it.
- `GET /api/news/alert` answers the daily check of the phones: news since the last one about the farmer's crops and schemes. It leaves out the last 90 minutes, as feeds come in hourly; the phone sends `until` back as the next `since`, so nothing is missed or told twice.

## Services (`booking`)

- A new service is only rows in `service_types` and `service_works` (names in en, te, hi; unit `ACRE`, `FOOT`, `HOUR`, `JOB`, `WORKER_DAY` or `KM`; `weather_rule` for the weather advice), no code. The app needs only a picture for it. There are ten: farm workers, goods transport, drone, borewell, tractor, JCB, combine harvester, transplanting machine, straw baler, motor repair. `TRACTOR` is connected to the `tractor` module, and `TRANSPORT` can belong to an order of the `market`.
- One role for all providers, `SERVICE_PROVIDER`. It can be chosen at the registration, and `PUT /api/services/mine` gives it to any user. Do not add a `ProfileCompletionChecker` for it: the app opens the form of farmers for an incomplete profile.
- Farmers see a `ServiceOffering` only when an admin approved it. Another licence number needs a new approval, prices and times do not. The photo of the licence is deleted with the decision.
- A provider is found when the PIN code of the work is within `radius_km` of the base PIN code, in a straight line. Positions are in `pincodes` (GeoNames, CC BY 4.0, the app must name it) and are right within some kilometres. `PincodeService` asks api.postalpincode.in once for a missing one; it has no position, so the one of similar PIN codes is taken.
- `SlotCalendar` works out the free times: weekly times without days off, `machines` bookings at the same time, 2 hours to 60 days ahead. Bookings take their time from the request on.
- Groups of workers have the unit `WORKER_DAY`: `machines` is the size of the group, and a booking takes `workers` places on `days` days in a row (1 to 7) at the same time. The backend works out the quantity (workers × days), and the limits of the price are workers. For days ask `isOn` and `lastDay()`, in queries `last_day`, which the database works out. The leader confirms that all are 18 or older, and of an ID with 12 digits (Aadhaar) only the last 4 are stored.
- Goods transport has the unit `KM`: each kind of vehicle has its largest load and can have a lowest charge, so use `WorkPrice.amount`. A booking has a `Trip` (unloading place, goods, load); its own place is where the goods are loaded, and only that must be within the radius. `PincodeService.roadKilometres` only estimates the road (straight line + 30%), no map service is asked. The driver enters the real km at the end.
- Take a time or change an offering only after `OfferingLock.lock`, which reads it again; steps of a booking lock the booking first, then the offering.
- Bookings keep name, phone, price and time from when they were made. The other side's phone is only sent while a booking is open or completed.
- `BookingExpiryJob` closes requests without an answer (24 hours, at the latest when the time begins), accepted work not finished after 7 days, and bookings of closed accounts.
- Farmers pay the provider directly. Agrivo keeps only the amount and whether it was paid.
- A farmer can add the cost of a finished booking to a crop: `POST /api/investments` with `bookingId` (`Investment.bookingId`), once per booking until that investment is removed. `POST /api/investments/split` makes one investment per crop from one cost, with or without a booking. `cultivation` depends on `booking`, never the other way round. Whether it was paid is only taken over when adding; later changes in one do not change the other.
- `service_events` is the history of a booking and the notices in one.

## Rent & Buy (`exchange`)

- Farmers offer tractors, motors, pipes and more to other farmers, for rent, for sale or both. A new kind is only a row in `exchange_kinds` (names in en, te, hi; `needs_papers` for things with an RC).
- Items appear at once, without an admin. Farmers can report them, and an admin keeps, removes or restores them (`ExchangeAdminService`).
- Every step takes `ItemLock` first: the row of the item is the only lock for the item and all its deals. `ItemCalendar` says how many pieces are free on a day. Only accepted deals take pieces, requests do not; a sold piece must be free on every later day. What is late still is not there today.
- Accepting declines the other requests that no longer fit (`TAKEN`). Completing a sale takes its pieces off, and the last one closes the item.
- Renting goes requested, accepted, handed over, completed; buying has no handing over. Prices are for one piece, the rent also for one day, and the last day counts.
- Phones and the exact place are only sent once the owner accepted (`DealStatus.showsPhone`). Farmers pay each other directly; Agrivo keeps only the amount, the deposit and whether it was paid.
- `ExchangeJob` closes requests without an answer (48 hours, at the latest at the end of the first day), rents that never began, sales not finished after 14 days and deals of closed accounts. It reminds both sides on the last day and once more when it is late.
- `tractor` and `cultivation` depend on `exchange`, never the other way round. It tells them with `DealChangedEvent` and asks `ItemPlans` before a deal is accepted.
- A tractor or equipment is offered with `POST /api/tractor-offers` (always one piece); `tractor_offers` connects it to its item. While it is rented out (`MachineRents`) it cannot be planned for jobs and takes no bookings, and planned work blocks accepting a rent. A sold tractor becomes inactive, sold equipment is hidden; their records stay.
- A finished rent can become one return (`TractorActivity.dealId`) for the owner of the machine, and investments (`Investment.dealId`, also split) for the farmer who rented. As with bookings, whether it was paid is only taken over when adding.
- It depends only on `catalog`, `farmer`, `identity` and `common`. `PageDTO` and `LocalText` are in `common`, shared with `booking`.

## Livestock (`livestock`)

- Everybody but inspectors sells and buys animals, not only farmers. A kind or breed is only a row in `livestock_kinds` or `livestock_breeds` (names in en, te, hi). The flags of a kind (`gives_milk`, `does_work`, `is_poultry`, `has_tag`, `fixed_sex`) say what the form asks for, so a new one needs no code.
- `LivestockAnimal` is for sale, `LivestockWanted` is what somebody wants to buy; both are a `Listing` with the same rules (`ListingRules`). They appear at once and are shown for 30 days; the owner is told 3 days before and can renew them.
- A pair is two animals with one price (`PriceFor.ALL`), sold only as a whole.
- A request comes from a buyer, or from a seller who answers a wanted post (`by_seller`); the other side answers within 48 hours. Several buyers can be accepted, as they want to see the animal first. Accepting takes nothing; only marking as sold takes the animals off and closes the requests that no longer fit. Accepted requests end after 14 days.
- Every step takes `LivestockLock` first: the row of the animal is the only lock for it and all its requests.
- Phones, the exact place and the ear tag number are only sent once a request was accepted. Agrivo takes no money.
- After the sale both sides can rate each other once (`RatingService`); the stars and comments are shown with the next animal. `RATED` is only told and no step of a request.
- A farmer can add a bought animal to the investments (`Investment.livestockRequestId`, also split), once until it is removed. `cultivation` depends on `livestock`, never the other way round. Its vehicle is a normal booking of the services and not connected to the request.
- All details are what the seller says; the app must say so. Cattle and buffaloes are only for farming, milk and rearing (`rearing_only`), and the seller confirms it (`confirmed`). Never add wild animals or sale for slaughter.
- Users can report animals and posts; an admin keeps, removes or restores them (`LivestockAdminService`).
- `livestock_events` is the history of a request and the notices in one. It depends only on `catalog`, `identity` and `common`.

## Storage (`storage`)

- Owners offer cold storages, warehouses and onion sheds; a new kind is only a row in `storage_types` (names in en, te, hi). Role `STORAGE_OWNER`, chosen at the registration or given when a farmer adds a storage.
- Farmers see a `Storage` only when an admin approved its licence. Another licence number or kind needs a new approval, price and space do not. The photo of the licence is deleted with the decision.
- Space is in quintals and time in months. Every step takes the lock of the storage first, and the space must be free on every day of the time. Accepted and stored goods take space, requests do not. Goods that stay too long still take theirs.
- requested, accepted, stored (what the owner weighed counts), completed. A part can be taken out before, which frees its space at once. The farmer can ask for more months, and the owner allows it if there is space.
- The rent is per quintal and started month, and loading is paid once. What the backend proposes at the end can be changed by the owner. Farmers pay the owner directly.
- The job closes requests without an answer and accepted goods that were not brought within 14 days, and reminds both sides before the time ends and when it is late.
- `cultivation` depends on `storage` and `shop`, never the other way round (`Investment.storageBookingId`, `Investment.shopOrderId`, also split).

## Shops (`shop`)

- One module for all kinds of agri input shops. A kind of goods is only a row in `shop_categories` (names in en, te, hi), which says which licence it needs, whether it has an expiry date, whether it is poison, and whether farmers ask for the price (`by_enquiry`, such as tractors). A new kind needs no code. Role `SHOP_OWNER`.
- An admin checks licences, not products. Every shop needs `BUSINESS`; seeds, fertilizers and pesticides need their own by law. A product is only seen while its licence is approved and not over. The photo of a licence is deleted with the decision.
- The price must not be above the MRP. Expired goods are hidden at once. A pesticide needs its CIB registration number and the colour of its label; keep both, and the warning in the app.
- An order is from one shop. The amount the farmer saw is sent along, and the order is refused when it is no longer right. Accepting takes nothing: the stock is taken with the order and put back when it is declined, cancelled or expired. Move stock only after all checks.
- placed, accepted, ready (or on the way), completed. The farmer collects it, or the shop delivers within its distance. Farmers pay the shop directly.
- Goods sold by enquiry have no order button: the farmer asks (loan, old one in exchange), the shop tells a price that is valid until a day, and the farmer orders at this price.
- Farmers can report a product; an admin keeps, removes or restores it.

## Booked tractor work

- The service `TRACTOR` is connected to the `tractor` module. Only `tractor` depends on `booking`: it listens to `BookingChangedEvent` and tells through `OtherWork` when its machines are busy.
- The end of a work code after `TRACTOR_` is an `EquipmentType` (`TRACTOR_ROTAVATOR`). A new work needs both.
- An accepted booking becomes one `TractorSchedule` with `booking_id` (`BookingJobs`), if the provider has a tractor. The booking decides: starting the job starts the booking, but finishing and cancelling is refused in the tractor module and done in the booking.
- A booking can have one return (`TractorActivity.bookingId`). It takes over whether the booking was paid; later payments in one do not change the other.
- Planned jobs take a tractor from the free times: 1 hour per acre, at least 1 and at most 12 (`TractorTimes`). Equipment is not counted.

## Tractor equipment

- `TractorEquipment` (rotavator, trailer and so on) has its own endpoints at `/api/tractor-equipment`. Removing it only hides it; its returns and expenses stay.
- A `TractorActivity` or `TractorExpense` needs a tractor, equipment or both. An activity without a tractor is a rental, so `tractor` can be null: queries must not lose these rows through an inner join.
- A planned job (`TractorSchedule`) can have equipment too. Finishing a job does not create a return; the app opens the return form filled in from the job. It can be paused (`PAUSED`): `worked_seconds` is the time before `clock_started_at`, so breaks do not count.
- The expenses of equipment are only its own. The diesel of the tractor is not divided.
- Diesel counts as an expense when it is bought. `fuel_litres` and `fuel_cost` of a `TractorActivity` are what one job used, for its profit only; never add them to the expenses.
- `EquipmentType` says what work needs: field work by the acre, the rest by the hour. `FuelMath.factor` corrects this with what the farmer bought. Farmers seldom fill the tank, so never calculate from one filling to the next.
- The diesel left in a tank is estimated by `FuelMath.left` and never stored. A `TractorFuelCheck` is the farmer's correction (left now, used more, lost); the estimate goes on from the latest one. Lost diesel is not an expense either.
- `DieselImportJob` loads the diesel prices of all districts from one public file (`diesel.feed.url`, a private project, so it can stop). Without a price of the district the one of the state counts, then what the farmer last paid. Read the file only as a whole; never send the place of a farmer.

## Ask Agrivo (`ai`)

- The AI only sorts a question into a `Topic`. It never gets records and never writes an answer: small models made up facts in Telugu and Hindi. `AssistantService` takes the figures from the services of the other modules, and the app writes the sentences.
- Fixed rules come before the AI: `PersonAnswers` finds names in the records, `QuestionReader` the year, crops and clear topics (tractor, mandi, orders), `PeriodReader` days and months. `Topic.PERSON` is never offered to the AI. After changing `topics.txt`, ask a real Ollama old and new questions, as a small model easily gets worse. Keep `Topic` and `resources/ai/topics.txt` the same.
- `OllamaTopicFinder` needs Ollama with `OLLAMA_MODEL` (default `llama3.2`) at `OLLAMA_URL`. To use another AI, write another `TopicFinder`. Tapped topics work without any AI. Never log questions.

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
- Endpoints that still receive a Long `farmerId` check it with `FarmerAccessService.requireOwnFarmer`. Lists of all farmers or users and deleting them need `ADMIN`. `EndpointAccessTest` fails for an endpoint that looks at neither the user nor a role.
- Logins are signed with `JWT_SECRET` (32 characters or more), from the environment or `local.properties`. Without it every restart logs everybody out.
- Forgot password (`PasswordResetService`): a one-time code by email or from an admin. Its public endpoints must answer the same for unknown phone numbers. Emails need `MAIL_USERNAME` and `MAIL_PASSWORD` (Gmail app password) in the environment or `local.properties`; texts are in `resources/mail`. Never log codes or addresses.
- A login lasts 30 days (`LoginService`). The app renews it once a day with `POST /api/users/me/login/renew`; it keeps its id. `POST /api/users/me/logout` ends one login (`ended_logins`).
- `LoginCheck` runs with every request: a reset or changed password, a closed account and signing out end logins with 401 `SESSION_ENDED`. It also reads the roles from the database, as those in a login can be weeks old. Changing the password answers with a new login for that phone.
- Expose UUIDs in new endpoints, never Long IDs. `legacyFarmerId` in the login response is a temporary exception for legacy endpoints.
- Return `ApiResponse<T>` through `ApiResponseUtil` in new endpoints.
- Put `@Valid` on every `@RequestBody`.
- Throw `ResourceNotFoundException` for missing data and `BusinessRuleException` for a step that is not possible now; a plain `RuntimeException` returns 500.
- Use `BigDecimal` for new money fields and soft delete via `isActive`.
- Maintain backward compatibility.
- Handle HTTP status codes consistently.
- Document API changes.
- `GET /api/app/version` (public) gives `APP_OLDEST_VERSION`. Older apps only show "Please update", so raise it only after the new version is in the Play Store, and when an API change breaks older apps.
- The app sends its language in `Accept-Language`. Use `CropNameService.displayName` for local crop names.

## Testing

- Follow existing JUnit and Mockito conventions.
- Add unit tests for new business logic.
- Add integration tests where appropriate.
- Run the relevant Maven or Gradle test commands.
- Verify compilation before reporting completion.

## Known Issues

Remove each entry once it is fixed.

- `UserRepository` declares a UUID key, but `User`'s `@Id` is Long. Use `findByUserId`, not `findById`.

## Important Restrictions

- Never hardcode secrets.
- Never remove existing business logic without approval.
- Never introduce breaking API changes without explaining them.
- Never change database schema without explaining the impact.

