# SGT móvil

Aplicación Android de sgt para agentes de campo: registran terrenos a partir del archivo de la
estación total, vinculados a un beneficiario del padrón, y consultan en el mapa los terrenos ya
registrados. Kotlin y Jetpack Compose.

## Cómo inicia sesión

Android inicia sesión directamente con Staff mediante OpenID Connect y AppAuth. El cliente público
`sgt-mobile-dev` usa Authorization Code con PKCE. El agente escribe su contraseña en el navegador y
Staff vuelve a la app por `lat.soulware.sgt:/callback`.

Android pide por separado los tokens de SGT y Beneficiarios. Cada token se envía a su API como
`Authorization: Bearer`. Si el token del padrón vence, se puede renovar desde el paso de validación
del documento. Cuando vence el de SGT, se vuelve al inicio de sesión. La app guarda la sesión cifrada
con Android Keystore, fuera de las copias de seguridad. El cierre de sesión elimina la sesión local y
abre el cierre de Staff, con retorno por `lat.soulware.sgt:/logout`.

## Configuración (`.env`)

```bash
cp .env.example .env  # En PowerShell: Copy-Item .env.example .env
```

Gradle lee `.env` al compilar. **Usa solo la configuración pública de `.env.example`**. La APK incluye
estos valores. Las credenciales de usuarios, los secretos de cliente, las cadenas de conexión y los
tokens quedan fuera de la configuración de compilación.

| Variable | Qué es |
| --- | --- |
| `SGT_STAFF_ISSUER` y `SGT_STAFF_CLIENT_ID` | Emisor y cliente público de Staff. |
| `SGT_AUTH_REDIRECT_URI` y `SGT_LOGOUT_REDIRECT_URI` | Enlaces de retorno exactos registrados en Staff. |
| `SGT_API_URL` y `SGT_API_AUDIENCE` | Origen de la API de terrenos y audiencia de su token. |
| `SGT_BENEFICIARIOS_API_URL` y `SGT_BENEFICIARIOS_API_AUDIENCE` | Origen del padrón y audiencia de su token. |
| `SGT_MAP_TILES_URL` | Las teselas del mapa base (OpenStreetMap). |

### Contra servicios locales

El archivo de ejemplo apunta al entorno de desarrollo de Render. Para probar localmente configura
`SGT_STAFF_ISSUER=http://localhost:8082`, `SGT_API_URL=http://localhost:8080` y
`SGT_BENEFICIARIOS_API_URL=http://localhost:8081`. Staff y ambas APIs deben usar el mismo emisor y
Staff local debe tener el registro público del cliente móvil con acceso a los dos recursos.

```bash
adb reverse tcp:8080 tcp:8080
adb reverse tcp:8081 tcp:8081
adb reverse tcp:8082 tcp:8082
```

Solo los builds de debug permiten HTTP sin cifrar, y únicamente hacia `localhost` y `10.0.2.2`.

## Arquitectura

Hexagonal, por módulo. Cada módulo tiene sus capas:

```
identity/       inicio y cierre de sesión con Staff
beneficiaries/  el padrón de beneficiarios
plots/          terrenos: lectura del archivo, área, mapa, cruces y registro
shell/          inicio, navegación
shared/         Outcome, clientes HTTP, tema y componentes de diseño
```

- `domain/`: modelos, servicios puros (área por la fórmula del shoelace, conversión UTM→WGS84,
  detección de cruces, lectura PNEZD, todo portado de la web) y **puertos** (`PlotRegistry`,
  `BeneficiaryRegistry`, `IdentityProvider`, `StationFileReader`). No depende de Android ni de HTTP.
- `application/`: casos de uso (`RegisterPlot`, `CheckCrossings`, `LoadStationFile`, `PlotLookup`,
  `IdentityService`…), que solo conocen los puertos.
- `infrastructure/`: **adaptadores** (AppAuth, Retrofit, `ContentResolver`).
- `presentation/`: pantallas Compose y ViewModels con `StateFlow`.

`AppContainer` es la raíz de composición: el único lugar que decide qué adaptador implementa cada
puerto.

## Registro de un terreno

1. **Beneficiario**: se valida el documento (DNI, carné de extranjería o pasaporte) en el padrón.
   SGT confirma que ese documento todavía puede registrar un terreno.
2. **Archivo**: se lee la exportación PNEZD de la estación total (máx. 20 MB) y se calcula el área.
3. **Mapa**: el terreno se muestra sobre los terrenos registrados cercanos y se resaltan en rojo los
   que parece cruzar. Es solo una pista: sgt tiene la última palabra.
4. **Revisión y registro**: hasta que sgt confirma, el terreno es un borrador que existe solo en la
   app. Si sgt lo rechaza por superposición, la app vuelve al mapa con los terrenos en conflicto
   resaltados. Si el beneficiario ya tiene un terreno al confirmar el registro, la app vuelve al paso
   del documento y conserva el archivo.

## Tests

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Usa Android SDK API 37 y el JDK 25 configurado para el daemon de Gradle. En el emulador o teléfono,
inicia sesión con una cuenta de prueba de agente de campo, valida un documento de prueba, registra un
terreno con un archivo PNEZD y verifica que aparezca en el mapa. Cierra sesión y comprueba el regreso
a la pantalla de acceso. En Windows puedes ejecutar los mismos objetivos con `gradlew.bat`.
