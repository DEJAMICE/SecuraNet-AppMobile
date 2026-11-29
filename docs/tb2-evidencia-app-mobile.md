# TB2 · Evidencia To-Be de la App Android (para la sección 8.3.3.4)

Repositorio: `DEJAMICE/SecuraNet-AppMobile` · Kotlin + Jetpack Compose · Backend: `https://backend-api-21zu.onrender.com/api/v1`
Mapas: OpenStreetMap (osmdroid) · Rutas por calles: OSRM (`routing.openstreetmap.de`) · Direcciones: Nominatim. Ninguno necesita API key.

## 1. Qué se implementó (borrador para el informe)

- **TS01 · Feature flags.** `FeatureFlagsRepository` (`data/ExperimentsData.kt`) consulta `GET /api/v1/features` al abrir la app y cada vez que cambia la sesión. Envía `Authorization: Bearer` si hay sesión y siempre `X-Client-Id` (identificador de instalación). Si la red falla, todos los flags valen `false` y el usuario queda en la variante A (control).
- **US26 · Consentimiento.** Aviso de privacidad la primera vez que el usuario entra (`ui/main/ConsentSheet.kt`: «Aceptar y participar» / «No, gracias») y switch **«Participar en mejoras del producto»** en Perfil → Privacidad. Ambos guardan la decisión con `PATCH /api/v1/users/me/preferences` (`analyticsConsentGranted`).
- **TS04 · AnalyticsTracker.** Solo registra eventos si el usuario dio su consentimiento. Envía `POST /api/v1/experiments/events` con `experimentId`, `variant` (B si el flag está activo, A si no), `platform = android`, `appVersion` y `clientId`. Nunca envía nombre, teléfono, correo ni coordenadas exactas. Firebase Analytics queda listo para conectarse en `sendToFirebase()`.
- **EXP-01 · US17/US18.** Con `exp01_configurable_countdown = true`:
  - Perfil → **Alertas automáticas** permite elegir 5, 7 o 10 s (`PATCH /users/me/preferences`).
  - Dispositivos → **Simular caída** (con el sensor vinculado) inicia una cuenta regresiva con ese tiempo, vibración intermitente y el botón gigante **«ESTOY BIEN»** (`ui/home/ImOkFullScreen.kt`).
  - En A: 5 s fijos con la pantalla clásica.
  - Si llega a 0, la alerta se registra con `POST /api/v1/Alerts` usando la ubicación GPS real.
- **EXP-02 · US19/US20.** Con `exp02_safe_route_nav = true`:
  - aparece la pestaña **«Ruta segura»**, que reúne el mapa real y la capa de **reportes comunitarios**;
  - el Inicio muestra la tarjeta **«¿A dónde vas?»**.
  - En A, el planificador se abre desde el chip «Ruta segura» del mapa.
  - Las rutas van por calles reales. La app elige como **ruta segura** la que cruza menos zonas de riesgo (si hace falta, pide desvíos alrededor de la zona) y la compara con la **ruta rápida**.
  - Iniciar llama a `POST /Tracking/start`; durante el recorrido se envían puntos con `POST /Tracking/points`, y «Llegué seguro» llama a `POST /Tracking/{id}/stop`.
- **EXP-03 · US21/US22.** Con `exp03_trust_onboarding = true`, justo después de registrarse aparece un asistente de 3 pasos (`ui/onboarding/TrustOnboardingScreen.kt`):
  1. Por qué agregar un contacto.
  2. Datos del contacto.
  3. Vista previa de privacidad: «Verá tu ubicación solo cuando actives el seguimiento o un SOS», con un ejemplo de la notificación que recibirá.

  El contacto se guarda como **prioritario** (`POST /contacts` con `accessLevel = Primary`). «Lo haré después» lo omite. En A, el usuario va directo al Inicio y solo se registra la exposición.
- **EXP-04 · US23.** Con `exp04_risk_zone_nudge = true`, durante una ruta activa, al acercarse a menos de 200 m de una zona de riesgo aparece la hoja **«Zona de riesgo reportada cerca · Desvío seguro: +N min»** con el motivo, **«Tomar desvío seguro»** (recalcula la ruta evitando la zona) y «Seguir por mi ruta».
  - **Nunca se muestra si hay una alerta SOS en curso** (`EmergencyState`).
  - Wizard of Oz: al iniciar la ruta se coloca un «reporte comunitario reciente» junto al trayecto.
  - «Simular recorrido (demo)» recorre la ruta para mostrar el aviso sin moverse.

### Pantallas M01–M12 implementadas

| ID | Pantalla | Estado |
|---|---|---|
| M01 | Bienvenida (carrusel + Crear cuenta / Iniciar sesión) | ✅ |
| M02 | Registro / Inicio de sesión | ✅ |
| M03 | Permisos con justificación (ubicación, Bluetooth, notificaciones) | ✅ |
| M04 | Inicio · Mapa real con zonas, puntos seguros, reportes, SOS 3 s, «Reportar», campana | ✅ |
| M05 | Ruta segura (búsqueda, ruta segura vs rápida, compartir recorrido) | ✅ |
| M06 | Navegación y seguimiento (posición en vivo, puntos al backend, «Llegué seguro») | ✅ |
| M07 | Alerta SOS enviada (estado del envío, contactos, mapa, 105, cancelar 2 s) | ✅ |
| M08 | Detección de anomalía (cuenta regresiva / «ESTOY BIEN») | ✅ |
| M09 | Dispositivos IoT (vincular, probar, reconectar, simular caída) | ✅ |
| M10 | Red de confianza (prioritarios, buscador, agregar / editar) | ✅ |
| M11 | Reportar incidente + lista con Validar / Refutar / Ver mapa | ✅ |
| M12 | Perfil, plan, privacidad, alertas automáticas, historial completo, notificaciones | ✅ |

## 2. Eventos implementados (tracking plan 8.2.8)

| Evento | Experimento | Cuándo se dispara | Parámetros |
|---|---|---|---|
| `exp_exposure` | EXP-01/02/03/04 | Primera vez que el usuario ve la pantalla del experimento o su equivalente en A (una vez por sesión, solo con consentimiento) | — |
| `dashboard_viewed` | EXP-02 | Se muestra el Inicio | — |
| `nav_tab_selected` | EXP-02 | Toque en una pestaña | `tab_name` |
| `route_search_started` | EXP-02 | Se abre el buscador de ruta | `entry_point` (`tab`, `dashboard_card`, `map_chip`) |
| `report_layer_viewed` | EXP-02 | Se activa la capa de reportes (B) | `report_count` |
| `safe_route_started` | EXP-02 | «Iniciar ruta segura» | `transport_mode`, `route_risk_score`, `route_kind`, `shared` |
| `route_completed` / `route_abandoned` | EXP-02 | «Llegué seguro» / «Detener seguimiento» | `duration_min`, `detours_taken` |
| `onboarding_step_viewed` | EXP-03 | Se muestra el paso n del asistente (B) | `step` |
| `onboarding_skipped` | EXP-03 | «Lo haré después» (B) | `step` |
| `risk_nudge_shown` | EXP-04 | Se muestra el aviso de zona (B) | `zone_id`, `reason_type`, `extra_minutes` |
| `detour_accepted` / `detour_dismissed` | EXP-04 | «Tomar desvío seguro» / «Seguir por mi ruta» | `zone_id`, `response_ms` |
| `sos_initiated` | — | Se empieza a presionar el botón SOS | `trigger = screen` |
| `auto_alert_triggered` | EXP-01 | El sensor detecta una caída | `countdown_seconds`, `sensor_type` |
| `countdown_cancelled` | EXP-01 | «ESTOY BIEN» / «Cancelar» durante la cuenta regresiva | `elapsed_ms`, `countdown_seconds`, `source` |
| `countdown_setting_changed` | EXP-01 | Cambio en Alertas automáticas (B) | `countdown_seconds`, `value_seconds` |
| `alert_dispatched` | EXP-01 | La alerta se registró en la API | `source` (`manual` / `sensor`), `elapsed_ms` |

`contact_added`, `contact_priority_set`, `alert_resolved` y `risk_zone_exposure` se registran en el servidor (TS02). Una prueba automatizada (`ExperimentsTest.kt`) verifica que todos los nombres de eventos cumplan `^[a-z][a-z0-9_]*$`.

## 3. Cómo comprobar que los eventos llegan

1. Logcat: filtra por `SecuraNetAnalytics` (envíos) y `SecuraNetFlags` (flags recibidos).
2. Con el consentimiento **denegado** solo aparece `skip '...' (no analytics consent)` y ninguna llamada a `/experiments/events`.
3. Swagger: `GET /api/v1/experiments/events` y `GET /api/v1/experiments/summary`.

**Modo QA (solo build de depuración):** Perfil → «Herramientas QA» → **Forzar variante B** activa los 5 experimentos en el dispositivo para probarlos con cualquier cuenta. Mientras está activo **no se envía ningún evento** (`QA override on — not sent`), así los datos del experimento no se contaminan. Se desactiva solo al cerrar la app. Para el video oficial usa la cuenta demo, que recibe los flags reales.

## 4. Guion para el video (Variante B con la cuenta demo)

1. **Bienvenida** → «Crear cuenta» con un correo nuevo (o «Iniciar sesión» con la demo) → **Permisos** → «Permitir y continuar».
2. **Aviso de privacidad** → «Aceptar y participar».
3. (Cuenta nueva en B) **Asistente EXP-03**: pasos 1–3 → «Guardar como contacto prioritario».
4. **Inicio**: mapa real, zonas de riesgo, tarjeta **«¿A dónde vas?»**, pestaña **Ruta** y campana.
5. «¿A dónde vas?» → «Av. Salaverry cdra. 24» → **Trazar ruta segura** → comparar ruta segura y ruta rápida → **Iniciar ruta segura**.
6. **Simular recorrido (demo)** → aparece **«Zona de riesgo reportada cerca»** → **Tomar desvío seguro** → la ruta se recalcula → **Llegué seguro**.
7. Pestaña **Ruta** → chip **Reportes comunitarios** → «Ver lista de reportes» → Validar un reporte → **Reportar** un incidente nuevo.
8. **Perfil** → **Alertas automáticas: 10 s** → **Dispositivos** → **Simular caída** → **ESTOY BIEN**. Repetir sin tocar → alerta enviada → **Estoy a salvo** (2 s).
9. **Perfil** → «Ver todo el historial» → marcar una alerta activa como resuelta.

**Variante A (control):** con una cuenta normal (flags al 0 %) no aparecen la tarjeta, la pestaña Ruta, el asistente, el aviso de zona ni «Alertas automáticas», y «Simular caída» usa 5 s con la pantalla clásica.

## 5. Pendiente

- Conectar **Firebase Analytics** (`google-services.json` + plugin) y distribuir el APK con **Firebase App Distribution** (`applicationId` actual: `com.example.securanet`).
- Para producción con muchos usuarios, cambiar los mapas a un proveedor con key (MapTiler, Stadia o Google) en `ui/map/SecuraMap.kt`. Los servidores públicos de OpenStreetMap, OSRM y Nominatim son solo para uso ligero.
- Bluetooth real con el hardware: el escaneo BLE sigue simulado.
