# Ecosistema de comercio digital: arquitectura y funcionamiento

Proyecto de la Unidad II, Desarrollo de Aplicaciones Móviles. Una aplicación web y una aplicación móvil en Flutter, ambas conectadas a un mismo backend (`onboarding`) que integra los servicios REST de Gesto Pago (PuntoRed).

## 1. Arquitectura

```
App web (HTML, CSS, JS)  ─┐
                          ├──HTTPS/JSON──>  Backend onboarding (Spring Boot 4, Java 21)  ──HTTPS──>  Gesto Pago
App móvil (Flutter)      ─┘                        │                                                  (PuntoRed)
                                                   └──> PostgreSQL 17
```

- **Las dos aplicaciones solo hablan con el backend.** Nunca con Gesto Pago. Así las credenciales del proveedor, la llave de cifrado y la lógica de negocio quedan en un solo lugar y no se duplican.
- **Capas del backend:** `controller` (HTTP y validación con `@Valid`), `service` (reglas de negocio), `repository` (Spring Data JPA), `integration/gestopago` (cliente del proveedor), `security` (JWT y TOTP), `exception` (manejo centralizado con `@RestControllerAdvice`) y `dto` (los datos que entran y salen; nunca se exponen las entidades).
- **Tablas:** `usuarios`, `sesiones`, `usuario_2fa` y `compras` (scripts `database/01` a `05`).

## 2. Autenticación, doble factor y sesión única

Flujo de acceso, igual en web y móvil:

1. `POST /auth/login` valida correo y contraseña (BCrypt) y devuelve un **token temporal de 5 minutos**. Todavía no da acceso a nada.
2. La primera vez, `POST /auth/2fa/configurar` entrega el secreto y el URI `otpauth` para registrarlo en una app autenticadora (Google o Microsoft Authenticator).
3. `POST /auth/2fa/verificar` recibe el token temporal y el código de 6 dígitos. **El servidor valida el código** (TOTP, RFC 6238: SHA-1, 6 dígitos, periodos de 30 s, tolerancia de ±1 periodo) y, si es correcto, crea la sesión y devuelve el **token de sesión (JWT)**, que dura 30 minutos.
4. `POST /auth/logout` cierra la sesión.

Reglas de seguridad de este flujo:

- **Una sola sesión activa por usuario.** Si ya existe una, la verificación responde `409` e indica en qué dispositivo está. El cliente pide confirmación y repite con `cerrarSesionAnterior: true`; la sesión anterior pasa a `REEMPLAZADA` y su token deja de funcionar al instante. Además la base de datos lo garantiza con un índice único parcial sobre `sesiones (usuario_id) WHERE estado = 'ACTIVA'`, de modo que dos inicios simultáneos no pueden colarse.
- **Revocación real.** El `jti` del JWT es el id de la fila en `sesiones`. En cada petición el filtro valida la firma, la expiración **y** que la sesión siga `ACTIVA` en la base de datos.
- **Un código no se usa dos veces.** Se guarda el último periodo aceptado (`ultimo_contador`) y se rechaza cualquier código de un periodo igual o anterior.
- **Credenciales inválidas y usuario inexistente producen el mismo error** y se compara contra un hash ficticio, para no revelar qué correos existen ni por el tiempo de respuesta.
- Los tokens de desafío y de sesión llevan un tipo y no se pueden usar en lugar del otro.

## 3. Endpoints del backend

| Método | Ruta | Entrada | Respuesta |
|---|---|---|---|
| POST | `/auth/login` | `correo`, `password`, `dispositivo` (`WEB` o `MOVIL`) | `tokenTemporal`, `siguientePaso` (`CONFIGURAR_2FA` o `VERIFICAR_2FA`) |
| POST | `/auth/2fa/configurar` | `tokenTemporal` | `secreto`, `uriOtpauth` |
| POST | `/auth/2fa/verificar` | `tokenTemporal`, `codigo`, `cerrarSesionAnterior` | `token`, `expira`, `dispositivo`; `409` si hay otra sesión |
| POST | `/auth/logout` | Bearer | Confirmación |
| GET | `/productos` | Bearer | Catálogo de productos del proveedor |
| POST | `/compras` | Bearer, `llave`, `idServicio`, `idProducto`, `referencia`, `monto` | Compra y su estado |
| POST | `/compras/conciliar` | Bearer, `llave` | Compra actualizada |
| POST | `/compras/historial` | Bearer, `pagina`, `tamanio` | Compras exitosas paginadas |

Todas las rutas protegidas exigen `Authorization: Bearer <token de sesión>`. Los datos viajan en el cuerpo JSON, sin parámetros en la URL.

## 4. Servicios de Gesto Pago utilizados

Servidor: `https://gestopago.portalventas.net`.

| Servicio | Método y ruta | Entrada | Salida |
|---|---|---|---|
| Autenticación | POST `/sistema/app/jwt-gp/authenticate/` | `idDistribuidor`, `codigoDispositivo`, `password` (en la URL) | JSON `{ token, success }`. El token dura 24 h y solo se permite uno por día. |
| Catálogo | GET `/sistema/service/getProductList.do` | Bearer | XML con `<producto>`: `idServicio`, `idProducto`, `servicio`, `producto`, `precio`, `tipoReferencia`, `idCatTipoServicio`, `legend` |
| Venta | POST `/sistema/service/sendTx.do` | Bearer y formulario `random` + `signed` | XML con `ID_TX`, `NUM_AUTORIZACION`, `MONTO` y `MENSAJE` (`CODIGO`, `TEXTO`) |
| Confirmación | POST `/sistema/service/confirmTx.do` | Igual que la venta | XML; el código `06` indica transacción aplicada |

**Cifrado de la venta.** El campo `signed` es un JSON cifrado con **AES-256-CBC** (relleno PKCS5), con la llave y el IV en base64 que entrega el proveedor, y el resultado en base64. `random` es la marca de tiempo en milisegundos. El JSON lleva: `idServicio`, `idProducto`, `telefono`, `horaLocal` (`yyyyMMddHHmmss`, zona America/Mexico_City), `upc`, `unidad`, `referencia` (si aplica) y `montoPago`. La cabecera `X-API-Key` se envía solo si hay una configurada.

**Códigos de respuesta del proveedor que maneja el sistema:**

| Código | Significado | Estado de la compra |
|---|---|---|
| `01` | Operación realizada con éxito | `EXITOSA` |
| `06` | Transacción aplicada anteriormente (duplicada) | `RECHAZADA` (no se toma el folio de otra operación) |
| `82` | Tiempo de espera alcanzado en el proveedor | `POR_CONCILIAR` y se consulta `confirmTx` |
| `05` | IP no autorizada para el distribuidor (observado en las pruebas) | `RECHAZADA` |
| otro | Error del proveedor | `RECHAZADA` con su código |
| HTTP 403 | Token vencido | Se renueva el token y se reintenta una sola vez |

## 5. Compras

Estados: `PENDIENTE`, `EXITOSA`, `RECHAZADA` y `POR_CONCILIAR`. Solo una compra confirmada como exitosa por el proveedor aparece en el historial.

Flujo de `POST /compras`:

1. **Idempotencia.** El cliente genera una `llave` única por intento de compra. Si ya existe una compra con esa llave para el usuario, se devuelve la original **sin volver a llamar al proveedor**. La restricción única `(usuario_id, llave)` cubre además las peticiones simultáneas.
2. **Validación.** El producto debe existir en el catálogo vigente y el monto debe ser mayor o igual al precio del producto, con máximo dos decimales.
3. **Registro previo.** La compra se guarda como `PENDIENTE` y se le asigna un `upc` (identificador único para el proveedor, de 12 caracteres, derivado del id).
4. **Llamada a `sendTx`** y traducción de la respuesta a un estado.
5. **Falla de comunicación o timeout.** La compra queda `POR_CONCILIAR`. **El pago nunca se reenvía automáticamente**, porque no se sabe si el proveedor lo procesó. Se hace una consulta a `confirmTx`; si responde `06`, la compra pasa a `EXITOSA`.
6. `POST /compras/conciliar` repite esa confirmación a petición del usuario, solo dentro de las 24 horas que permite el proveedor.

Códigos HTTP de `POST /compras`: `201` compra exitosa, `200` compra rechazada, `202` compra pendiente de confirmación. Los errores previos al registro (validación, producto inexistente, catálogo no disponible) responden `4xx` o `5xx` y no generan ningún cargo.

Las interfaces muestran de forma distinta: compra exitosa, rechazada, pendiente y error de comunicación, y piden confirmación antes de enviar la operación.

## 6. Seguridad y protección de información

- Contraseñas con BCrypt. El token y las credenciales del proveedor, la llave AES, el secreto JWT y el `X-API-Key` se leen de variables de entorno o del perfil local, que está fuera del repositorio. Si falta alguna, la aplicación no arranca.
- El JWT se firma con una clave aleatoria de 48 bytes. Las clases con datos sensibles ocultan esos valores en `toString()`.
- Los logs registran el inicio y el fin de cada invocación al proveedor con su duración y código, pero **nunca** tokens, contraseñas, llaves ni cuerpos de petición. La URL de autenticación, que lleva la contraseña en la URL por diseño del proveedor, no se registra y las excepciones no conservan su causa original.
- El XML del proveedor se lee con DTD y entidades externas desactivados (protección contra XXE).
- Las respuestas de error usan mensajes genéricos; no exponen SQL, rutas ni trazas.
- La web escapa todo el texto dinámico antes de mostrarlo. Los tokens de sesión se guardan solo en memoria, no en el almacenamiento del navegador ni del dispositivo.
- CORS limitado a los orígenes configurados.

## 7. Pruebas

62 pruebas unitarias, todas en verde:

- `TotpServiceTest` (10): vectores oficiales del RFC 6238 y RFC 4648, tolerancia de periodos y rechazo de formatos inválidos.
- `JwtServiceTest` (8): sesión, desafío, token expirado, manipulado y firmado con otra llave.
- `GestopagoAesCipherTest` (5): coincidencia byte a byte con `openssl` y validación de la configuración.
- `CompraServiceTest` (17): éxito, rechazo, duplicado, timeout con y sin confirmación, error de autenticación, errores HTTP, llave repetida, conciliación y ventana de 24 horas.
- Lectores y generadores del proveedor (`GestopagoXmlParserTest`, `GestopagoTransaccionParserTest`, `JsonSimpleTest`): 16.
- `ProductoServiceTest` (6): catálogo y propagación de errores.

La prueba manual del escenario de sesión única (móvil y web con el mismo usuario) se ejecutó contra el backend real y su salida está guardada como evidencia.

## 8. Estado actual y limitaciones

- **El proveedor rechazó las consultas con el código `05`**: su respuesta indica que la IP desde la que se consulta no está en la lista de IPs válidas del distribuidor. La autenticación sí devuelve token. Por eso el catálogo y las compras reales **no pudieron probarse en vivo**; el comportamiento se verificó con pruebas unitarias y un proveedor simulado en las pruebas. Las aplicaciones muestran un aviso de servicio no disponible y no inventan datos.
- El JSON de `confirmTx` se armó igual que el de `sendTx`, porque la documentación no detalla sus campos. El código que significa "no aplicada" tampoco aparece en la documentación; por eso una compra cuya confirmación no dice "aplicada" se queda en `POR_CONCILIAR` en vez de darse por fallida.
- La regla de monto (mayor o igual al precio) es una suposición razonable a partir del catálogo; el proveedor valida además por su lado.
- El historial sale de la tabla `compras` propia, porque la documentación revisada no incluye un servicio de historial de transacciones.
- Mejoras pendientes: cifrar en la base de datos el secreto TOTP, guardar el token del proveedor de forma compartida si hubiera varias instancias, y automatizar la conciliación con una tarea programada.
- El IV fijo lo exige el proveedor; reutilizarlo es una debilidad conocida de CBC que no se puede corregir del lado del cliente.

## 9. Cómo ejecutar

1. PostgreSQL 14 o superior. Crear la base `onboarding_clientes` y ejecutar en orden `database/01_schema.sql` a `database/05_compras.sql`.
2. Copiar `application-local.properties.example` a `application-local.properties` y completar la conexión a la base, `seguridad.jwt.secreto` (48 bytes aleatorios en base64) y las credenciales de Gesto Pago (`gestopago.id-distribuidor`, `gestopago.codigo-dispositivo`, `gestopago.password`, `gestopago.aes-key`, `gestopago.aes-iv`).
3. `./mvnw spring-boot:run` (en Windows `.\mvnw.cmd spring-boot:run`). El backend queda en `http://localhost:8080`.
4. Web: abrir la carpeta `onboarding_web` con un servidor estático (por ejemplo, Live Server de VS Code en `http://127.0.0.1:5500`).
5. Móvil: en `onboarding_app`, `flutter run --dart-define=API_URL=http://<ip>:8080`. En el emulador de Android la dirección del equipo es `10.0.2.2`.
