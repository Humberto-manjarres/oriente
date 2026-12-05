# CLAUDE.md — oriente

Microservicio reactivo de una biblioteca (escritores, libros, categorías) con arquitectura hexagonal.

Este archivo es la fuente de verdad del proyecto y prevalece sobre los agentes (`.claude/agents`) y el skill `webflux-development`. Los patrones de código por capa están en `.claude/skills/webflux-development/SKILL.md`.

## Stack

- Java 17 (toolchain de Gradle)
- Spring Boot 4.2.0 / Spring Framework 7
- Spring WebFlux + Project Reactor
- Spring Data MongoDB Reactive (base de datos `oriente_db`)
- RabbitMQ con `spring-boot-starter-rabbitmq` (`RabbitTemplate`). En Boot 4, `spring-boot-starter-amqp` es el cliente genérico AMQP 1.0 y no trae `RabbitTemplate`.
- WebClient para el servicio externo de carátulas
- Spring Security WebFlux como OAuth2 Resource Server (`spring-boot-starter-security-oauth2-resource-server`) con JWT de Keycloak. El starter `spring-boot-starter-oauth2-resource-server` está deprecado en Boot 4.
- Lombok
- MapStruct 1.6.3
- Gradle (wrapper incluido)
- Pruebas: JUnit 5, Mockito, StepVerifier, WebTestClient

Grupo `com.biblioteca`, artefacto `oriente`, paquete base `com.biblioteca.oriente`.

## Estructura de paquetes

```
src/main/java/com/biblioteca/oriente
├── OrienteApplication.java
├── application
│   ├── UsecaseConfig.java                          @Bean por caso de uso
│   └── TransformerConfig.java                      @Bean por transformer (Mappers.getMapper)
├── domain
│   ├── model
│   │   ├── <contexto>
│   │   │   ├── <Entidad>.java                      Lombok @Data @Builder
│   │   │   └── gateway/<Entidad>Gateway.java       puerto de salida
│   │   └── exception/<Nombre>Exception.java        excepciones de dominio compartidas
│   └── usecase
│       └── <contexto>/<Entidad>UseCase.java        una clase por contexto, un método por operación
└── infraestructure
    ├── entry_points/reactive_web
    │   ├── exception
    │   │   ├── GlobalExceptionHandler.java         @RestControllerAdvice (compartido)
    │   │   └── ErrorResponse.java                  record de error
    │   ├── security
    │   │   ├── SecurityConfig.java                 SecurityWebFilterChain: reglas por ruta y rol
    │   │   ├── KeycloakRolesConverter.java         realm_access.roles → ROLE_<rol>
    │   │   └── SecurityErrorHandler.java           401/403 con ErrorResponse
    │   └── <contexto>
    │       ├── <Entidad>Controller.java            @RestController
    │       ├── <Entidad>DTO.java
    │       └── <Entidad>Transformer.java           MapStruct DTO ↔ dominio
    └── driven_adapters
        ├── reactive_repository/<contexto>_mongo
        │   ├── <Entidad>Entity.java                @Document
        │   ├── <Entidad>Repository.java            ReactiveMongoRepository
        │   ├── <Entidad>TransformerRepository.java MapStruct entity ↔ dominio
        │   └── <Entidad>Adapter.java               @Repository, implementa el gateway
        ├── reactive_web
        │   ├── base/Consumer.java                  base WebClient (GET/POST con plantilla de URI)
        │   └── <contexto>/<Entidad>ConsumerAdapter.java   implementa <Entidad>ConsumerGateway
        └── rabbitmq
            ├── RabbitMQConfig.java                 exchange, colas, bindings y conversor JSON
            └── <contexto>
                ├── <Entidad>CreadoMensaje.java     record: contrato del mensaje
                ├── <Entidad>MensajeTransformer.java MapStruct dominio → mensaje
                └── <Entidad>PublisherAdapter.java  implementa <Entidad>PublisherGateway

src/main/resources/application.yml                  configuración (puerto 8080, Mongo)
docker/keycloak/biblioteca-realm.json               realm local de Keycloak (roles, cliente y usuarios de prueba)
Dockerfile                                          imagen de la aplicación (build multi-etapa, JRE 17, usuario sin privilegios)
.dockerignore                                       solo envía al build gradlew, gradle/, *.gradle, lombok.config y src/
docker-compose.yml                                  entorno local completo: oriente + Mongo + RabbitMQ + Keycloak
```

Reglas de estructura:

- Respetar los nombres existentes tal cual: `infraestructure` (con "e"), `entry_points/reactive_web`, `driven_adapters/reactive_repository`, sufijo `_mongo`, `UsecaseConfig`.
- Endpoints con `@RestController`. **No usar Router/Handler** (`RouterFunction`) sin aprobación.
- Contextos en minúscula y singular: `escritor`, `libro`, `categoria`. Colecciones Mongo en plural: `escritores`, `libros`, `categorias`.
- Lo específico de un contexto va en su subpaquete; lo transversal (errores HTTP, configuración, excepciones de dominio) en su paquete compartido.
- No crear `application/config`, `port/in`, `port/out`, `domain/gateway` global ni otros paquetes sin aprobación.
- Cada tecnología de salida va en su propio paquete dentro de `driven_adapters`, como hermana de `reactive_repository`. Hoy existen `reactive_web` (WebClient) y `rabbitmq`. Una tecnología nueva (Kafka, etc.) requiere aprobación.
- Clientes bloqueantes (`RabbitTemplate`) se envuelven en `Mono.fromRunnable(...).subscribeOn(Schedulers.boundedElastic())`.

## Contextos

| Contexto | Estado |
|---|---|
| `escritor` | Implementado: crear (`POST /escritor` → 201; 409 si la identificación ya existe) y consultar por identificación (`GET /escritor/{identificacion}`). `identificacion` y `nombre` son obligatorios (400 si faltan; `nacionalidad` es opcional). `identificacion` es única (validación en el caso de uso + índice único en Mongo). Implementación de referencia. |
| `libro` | Implementado igual que `escritor`: crear (`POST /libro` → 201; 409 si la identificación ya existe) y consultar (`GET /libro/{identificacion}`). `identificacion`, `titulo` e `identificacionEscritor` obligatorios; `descripcion` opcional; `identificacion` única. Cada libro tiene un escritor y un escritor puede tener muchos libros. El libro guarda la `identificacionEscritor` (clave de negocio del escritor, no su id de Mongo). Al crear, el caso de uso valida con `EscritorGateway` que el escritor exista; si no existe, lanza `RecursoRelacionadoNoEncontradoException` → 422. Orden: obligatorios (400) → escritor existe (422) → duplicado (409) → insert → publicación. El GET devuelve los campos del libro con `identificacionEscritor`, no los datos del escritor. Al consultar, el caso de uso agrega `caratula` desde el servicio externo de carátulas (`LibroConsumerGateway` → `driven_adapters/reactive_web/libro/LibroConsumerAdapter`, `GET {api.caratula.url}{caratula.uri}{identificacion}` → `{"caratula": "..."}`). La carátula no se persiste ni se acepta desde el cliente; si el servicio falla, responde sin carátula o supera `api.caratula.timeout` (3s), el libro se devuelve con `caratula: null` y se registra `log.warn`. Al crear, después de guardar, se publica el libro (`LibroPublisherGateway` → `driven_adapters/rabbitmq/libro/LibroPublisherAdapter`) en el exchange direct `biblioteca.libros` con routing key `libro.creado`. Ese exchange enruta a la cola durable `libro.caratula.generar`, que escucha el servicio que genera la carátula. El mensaje es JSON `{id, identificacion, titulo, descripcion, identificacionEscritor}`, sin el nombre del escritor. La publicación usa confirmación del broker (`publisher-confirm-type: correlated`, `publisher-returns: true`, `template.mandatory: true`). Se considera publicada solo con *ack* y sin devolución, esperando como máximo `rabbitmq.libro.timeout-confirmacion` (3s). Un nack, un mensaje no enrutable (`312 NO_ROUTE`), un timeout o el broker caído producen `PublicacionNoConfirmadaException` o el error de conexión, que el adapter registra con `log.error`. El caso de uso igual responde 201: el mensaje se pierde, pero queda registrado. No reintentar sin un outbox aprobado. No se publica nada si el libro no se crea (400/409/422/500). |
| `categoria` | Esqueleto: `Categoria`, `CategoriaAdapter`, `CategoriaEntity`, `CategoriaRepository` vacíos. |

No completar `libro` ni `categoria` sin un requerimiento funcional aprobado (campos, obligatoriedad, unicidad, rutas, códigos HTTP).

## Dependencias permitidas

```
entry_points    -> domain.usecase, domain.model (mapear, excepciones)
domain.usecase  -> domain.model (entidad, gateway, exception)
driven_adapters -> domain.model (gateway, entidad)
application     -> usecase, gateway, transformers (solo registrar beans)
```

Prohibido:

- `domain` → Spring, Mongo, Jackson, MapStruct, `infraestructure`, `application`. En el dominio solo se permiten Java estándar, Lombok y Reactor.
- `entry_points` → `driven_adapters` o repositorios.
- `driven_adapters` → `domain.usecase` o `entry_points`.
- Casos de uso con `@Service` / `@Component`: se registran en `UsecaseConfig`.

## Convenciones de código

- Inyección por constructor con `@RequiredArgsConstructor` + `private final`; nunca `@Autowired` en campos.
- Gateways y casos de uso devuelven `Mono`/`Flux`; métodos en español `<accion><Entidad>` (`crearEscritor`, `consultarEscritor`).
- Gateways solo con operaciones que usa un caso de uso aprobado.
- Reglas de negocio en el caso de uso (p. ej. inexistente → `RecursoNoEncontradoException`); controllers y adapters sin lógica de negocio.
- Campos obligatorios: se validan al inicio del caso de uso (`null`, vacío o solo espacios = faltante), antes de llamar al gateway, y se reportan todos juntos con `CampoObligatorioException(recurso, campos)` → 400. No usar Bean Validation (`@NotBlank`/`@Valid`) sin aprobación: el proyecto no tiene `spring-boot-starter-validation`.
- MapStruct: `@Mapper` sin `componentModel`, métodos `toEntity`/`toDomain` (repositorio) y `toEntity`/`toDTO` (REST), registrados en `TransformerConfig`.
- Seguridad (`SecurityConfig`): todos los endpoints exigen `Authorization: Bearer <JWT>` emitido por Keycloak (`spring.security.oauth2.resourceserver.jwt.issuer-uri`, variable `KEYCLOAK_ISSUER_URI`).
  - `GET /escritor/*` y `GET /libro/*`: rol `lector` o `admin`.
  - `POST /escritor` y `POST /libro`: rol `admin`.
  - Cualquier otra ruta o método: denegado (`denyAll`). Por eso un método no declarado responde 401 sin token y 403 con token, en lugar de 405.
  - Los roles salen de `realm_access.roles` del token (`KeycloakRolesConverter`).
  - API sin estado: sin sesión, sin CSRF, sin formulario ni Basic.
  - Un endpoint nuevo debe agregarse explícitamente en `SecurityConfig`, con su rol.
- Errores de seguridad: los responde `SecurityErrorHandler` con el mismo `ErrorResponse`, porque ocurren antes del controller. 401 si falta el token o es inválido (con header `WWW-Authenticate: Bearer`); 403 si el token no tiene el rol. Se registran con `log.warn`.
- Errores HTTP solo en `GlobalExceptionHandler` con `ErrorResponse(status, error, message, path, timestamp)`. Mapeo vigente: `CampoObligatorioException` → 400, `RecursoNoEncontradoException` → 404, `RecursoDuplicadoException` → 409, `RecursoRelacionadoNoEncontradoException` (la petición referencia un recurso inexistente, p. ej. el escritor de un libro) → 422, `ServerWebInputException` (body ausente, JSON inválido) → 400, otras `ResponseStatusException` (405, 415…) → su propio código, `Exception` → 500 con mensaje genérico. Los 4xx se registran con `log.warn` y el 500 con `log.error` y stack trace. Códigos nuevos requieren aprobación.
- Rutas REST sin verbos en la URL: `POST /<contexto>` (201 con `@ResponseStatus(HttpStatus.CREATED)`, devolviendo `Mono<DTO>` sin `ResponseEntity` ni `Location`), `GET /<contexto>/{clave}`. No usar segmentos como `/crear` junto a `/{variable}`: generan rutas ambiguas.
- Prohibido en código productivo: `block()`, `subscribe()`, `Thread.sleep()`, `Future.get()`, `CompletableFuture.join()`, `System.out` / `System.err` (usar SLF4J `@Slf4j` en infraestructura).
- Para crear documentos usar `insert`, no `save` (evita upserts silenciosos).
- Claves de negocio únicas: validar en el caso de uso (→ `RecursoDuplicadoException`) y declarar `@Indexed(unique = true)` en la entity; el adapter traduce `DuplicateKeyException` a la misma excepción. Requiere `spring.data.mongodb.auto-index-creation: true` (ya configurado).
- Nunca credenciales en `application.yml`; usar variables de entorno.
- Mongo se configura con `spring.mongodb.uri` / `spring.mongodb.database` (Spring Boot 4). `spring.data.mongodb.uri` se ignora y hace que se escriba en la base `test`.

## Flujo de trabajo por fases

Cada fase requiere aprobación explícita del usuario (`aprobado`, `continuar`, `siguiente paso`, `generar`, `proceed`). El usuario puede aprobar una fase o un rango (p. ej. "Fases 3 a 7"); se ejecuta exactamente ese alcance y se detiene al final.

| Fase | Contenido | Responsable |
|---|---|---|
| 1 | Análisis del requerimiento y preguntas abiertas | `hexagonal-architect` |
| 2 | Diseño: paquetes, clases, rutas, códigos HTTP | `hexagonal-architect` |
| 3 | Modelo de dominio y excepciones | `webflux-developer` |
| 4 | Gateway del contexto | `webflux-developer` |
| 5 | Caso de uso | `webflux-developer` |
| 6 | Driven adapter: Entity, Repository, TransformerRepository, Adapter | `webflux-developer` |
| 7 | Entry point: DTO, Transformer, Controller | `webflux-developer` |
| 8 | Configuración (`UsecaseConfig`, `TransformerConfig`, `application.yml`) y manejo de errores | `webflux-developer` |
| 9 | Pruebas unitarias | `webflux-developer` |
| 10 | Verificación: compilación, pruebas y prueba manual con curl | `webflux-developer` |

- Nunca asumir requerimientos funcionales: preguntar atributos, obligatoriedad, unicidad, generación del id, rutas y códigos HTTP.
- Si el usuario pide implementar sin pruebas, se omite la fase 9 pero siempre se compila.
- Si solo se pide análisis o diseño, no generar código.

## Comandos

El `JAVA_HOME` del sistema puede apuntar a JDK 8; usar siempre el JDK 17:

```bash
cd /c/Sura/oriente
JAVA_HOME="/c/Program Files/Java/jdk-17" ./gradlew compileJava --console=plain
JAVA_HOME="/c/Program Files/Java/jdk-17" ./gradlew test --console=plain
JAVA_HOME="/c/Program Files/Java/jdk-17" ./gradlew bootRun
```

- Tras mover o renombrar clases: `clean compileJava` (descarta código MapStruct obsoleto).
- RabbitMQ local: contenedor `rabbitmq:3-management` en Rancher Desktop (`5672`; consola web en http://localhost:15672, `guest`/`guest`). La aplicación arranca aunque RabbitMQ no esté disponible; el exchange, la cola y el binding se declaran en la primera conexión. Variables: `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_VHOST`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD`.
- Keycloak local: contenedor `keycloak` (`quay.io/keycloak/keycloak:26.0.7`, `start-dev --import-realm`, `--restart unless-stopped`) en `http://localhost:8180`. La consola de administración usa `admin`/`admin`. El realm `biblioteca` se importa desde `docker/keycloak/biblioteca-realm.json` y contiene:
  - el cliente público `oriente-postman` (password grant);
  - los usuarios `lector`/`lector123` (rol `lector`) y `admin`/`admin123` (rol `admin`).

  Credenciales solo para uso local. Para obtener un token:
  `curl -X POST http://localhost:8180/realms/biblioteca/protocol/openid-connect/token -d grant_type=password -d client_id=oriente-postman -d username=admin -d password=admin123`.
  La aplicación arranca aunque Keycloak no esté disponible, pero rechaza con 401 los tokens que no puede validar.
- Docker (imagen de la aplicación):
  - Construir: `docker build -t oriente:0.0.1-SNAPSHOT .`. Compila con `bootJar` dentro de la imagen (no corre pruebas; esas se corren con `./gradlew test`) y separa el jar en capas. La imagen no contiene credenciales.
  - Ejecutar contra los servicios locales (Mongo instalado en Windows, RabbitMQ y Keycloak en contenedores), que se alcanzan con `host.docker.internal`:
    ```bash
    docker run -d --name oriente -p 8080:8080 \
      -e MONGODB_URI=mongodb://host.docker.internal:27017/oriente_db \
      -e RABBITMQ_HOST=host.docker.internal \
      -e SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWKSETURI=http://host.docker.internal:8180/realms/biblioteca/protocol/openid-connect/certs \
      oriente:0.0.1-SNAPSHOT
    ```
  - Keycloak firma los tokens con `iss=http://localhost:8180/realms/biblioteca` (la URL que usa Postman). Por eso no se cambia `KEYCLOAK_ISSUER_URI`: el emisor debe coincidir. Solo se indica, con `JWKSETURI`, de dónde descarga el contenedor las claves públicas.
- Docker Compose (entorno completo, forma recomendada): `docker compose up -d --build` levanta `mongo` (8.0.5), `rabbitmq` (3.13.7), `keycloak` (26.0.7, importa `docker/keycloak`) y `oriente`, que arranca cuando los otros tres están sanos (healthchecks).
  - Se comunican por nombre de servicio en la red del compose. Puertos en tu máquina, configurables por variable: app `ORIENTE_HOST_PORT` (8080), Mongo `MONGO_HOST_PORT` (27018, para no chocar con el Mongo de Windows), RabbitMQ `RABBITMQ_HOST_PORT` (5672) y `RABBITMQ_CONSOLE_PORT` (15672), Keycloak `KEYCLOAK_HOST_PORT` (8180).
  - Choca con los contenedores sueltos `rabbitmq` y `keycloak` y con un `bootRun` en el 8080: detenerlos antes (`docker stop rabbitmq keycloak`) o cambiar los puertos.
  - RabbitMQ usa el usuario `oriente`/`oriente` (`RABBITMQ_USERNAME`/`RABBITMQ_PASSWORD`): `guest` no puede conectarse desde otro contenedor.
  - Keycloak tiene `KC_HOSTNAME=http://localhost:<puerto>`: los tokens llevan ese `iss` aunque la app descargue las claves por `http://keycloak:8080`.
  - El Mongo del compose es una base nueva (volumen `oriente_mongo-data`), distinta del Mongo de Windows: hay que crear escritores de nuevo.
  - `docker compose down` conserva los datos; `docker compose down -v` los borra.
- `curl` de Git Bash daña los caracteres no ASCII (ñ, tildes) pasados con `-d '...'` y la API responde 400. Para esos casos, enviar el JSON desde un archivo (`--data-binary @libro.json`) o usar Postman.
- `bootRun` y `OrienteApplicationTests` requieren Mongo en `localhost:27017`. Una petición exitosa escribe datos reales: avisar al usuario, informar los ids creados y detener la aplicación al terminar.

## Deuda conocida

No corregir sin aprobación; señalarla cuando la tarea toque esos archivos.

- `build.gradle` define `lombokMapstructBindingVersion` pero no declara `lombok-mapstruct-binding`.
- `application.properties` repite `spring.application.name` (la configuración real está en `application.yml`).
## Git

- Ramas: `feature/<id>`, `bugfix/<id>`, `lab/<descripcion>`, en minúscula y con `_`.
- Commits en inglés: `<type>(<scope>): <subject>` (`feat`, `fix`, `docs`, `refactor`, `test`, `chore`, `build`, `config`…).
- No hacer commit, push, merge ni PR sin aprobación explícita.
