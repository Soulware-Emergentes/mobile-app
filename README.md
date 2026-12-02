# SGT móvil

Aplicación Android de sgt para agentes de campo: registran terrenos a partir del archivo de la
estación total, vinculados a un beneficiario del padrón, y consultan en el mapa los terrenos ya
registrados. Kotlin y Jetpack Compose.

## Cómo inicia sesión

Con el single sign-on de la institución (OpenID Connect), a través del BFF de sgt, igual que la
aplicación web. La app no pide correo ni contraseña y no guarda ningún token:

1. La app llama a `POST /bff/mobile/login` y abre en una Custom Tab la página de staff que el BFF le
   devuelve.
2. La persona inicia sesión en staff. Staff la redirige al deeplink de la app,
   `lat.soulware.sgt://callback`, que corresponde al cliente `sgt-mobile-dev` registrado en staff.
3. La app entrega esa respuesta a `POST /bff/mobile/callback`. El BFF canjea el código con el secreto
   del cliente, guarda los tokens y responde con la siguiente página: un viaje silencioso por el token
   del padrón de beneficiarios.
4. Desde ese momento la app solo tiene la cookie de sesión del BFF. La guarda cifrada con una clave del
   Android Keystore y llama a `/api/sgt/**` y `/api/beneficiarios/**` a través del BFF.

## Configuración (`.env`)

```bash
cp .env.example .env
```

Gradle lee `.env` al compilar (plugin `co.uzzu.dotenv.gradle`) y lo inyecta en `BuildConfig` y en el
manifest. **En `.env` solo van valores que una APK puede revelar**: cualquiera puede descompilar la
app, así que nunca deben ir contraseñas, secretos de cliente ni cadenas de conexión a la base de
datos. La app no se conecta a la base de datos: todo pasa por el BFF.

| Variable | Qué es |
| --- | --- |
| `SGT_BFF_URL` | El BFF de sgt. En dev, `https://sgt-bff-dev.onrender.com`. |
| `SGT_MAP_TILES_URL` | Las teselas del mapa base (OpenStreetMap). |
| `SGT_AUTH_SCHEME` | El esquema de los deeplinks, `lat.soulware.sgt`. Debe coincidir con el cliente registrado en staff. |

### Contra servicios locales

Con el BFF en `localhost:8090` y staff en `localhost:8082`, usa `SGT_BFF_URL=http://localhost:8090` y
deja que el emulador llegue a ambos:

```bash
adb reverse tcp:8090 tcp:8090
adb reverse tcp:8082 tcp:8082
```

Solo los builds de debug permiten HTTP sin cifrar, y únicamente hacia `localhost` y `10.0.2.2`.

## Arquitectura

Hexagonal, por módulo. Cada módulo tiene sus capas:

```
identity/       inicio y cierre de sesión con staff, vía el BFF
beneficiaries/  el padrón de beneficiarios
plots/          terrenos: lectura del archivo, área, mapa, cruces y registro
shell/          inicio, navegación
shared/         Outcome, cliente HTTP del BFF, tema y componentes de diseño
```

- `domain/`: modelos, servicios puros (área por la fórmula del shoelace, conversión UTM→WGS84,
  detección de cruces, lectura PNEZD, todo portado de la web) y **puertos** (`PlotRegistry`,
  `BeneficiaryRegistry`, `IdentityProvider`, `StationFileReader`). No depende de Android ni de HTTP.
- `application/`: casos de uso (`RegisterPlot`, `CheckCrossings`, `LoadStationFile`, `PlotLookup`,
  `IdentityService`…), que solo conocen los puertos.
- `infrastructure/`: **adaptadores** (Retrofit contra el BFF, `ContentResolver`).
- `presentation/`: pantallas Compose y ViewModels con `StateFlow`.

`AppContainer` es la raíz de composición: el único lugar que decide qué adaptador implementa cada
puerto.

## Registro de un terreno

1. **Beneficiario**: se valida el documento (DNI, carné de extranjería o pasaporte) en el padrón.
2. **Archivo**: se lee la exportación PNEZD de la estación total (máx. 20 MB) y se calcula el área.
3. **Mapa**: el terreno se muestra sobre los terrenos registrados cercanos y se resaltan en rojo los
   que parece cruzar. Es solo una pista: sgt tiene la última palabra.
4. **Revisión y registro**: hasta que sgt confirma, el terreno es un borrador que existe solo en la
   app. Si sgt lo rechaza por superposición, la app vuelve al mapa con los terrenos en conflicto
   resaltados.

## Tests

```bash
./gradlew :app:testDebugUnitTest
```
