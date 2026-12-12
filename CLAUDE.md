# Alisio

Launcher Android personal para un Galaxy S26 Ultra. **Lee `docs/PLAN.md` antes de tocar nada**: es la fuente de verdad (alcance por fases, arquitectura, diseño y reglas de §10). Lo que se descubra al implementar va a su §11.

Estado: fases 0 a 6 implementadas (la 6 es el rediseño de `docs/DISENO.md`); en curso la fase 7, con su alcance y sus entregas (N1–N2, E1–E13c, E14a–c, G1–G4) en §8 del plan. Ya hechos en ella: Trazo nuevo, personalización, ideas de `docs/IDEAS.md` y Gemini Nano en la barra (G1–G2); quedan el buscador, más personalización, las escenas, las mejoras de *Ahora* y G3–G4.

## Requisitos

- JDK 21 y Android SDK con `platforms;android-37.2` y `build-tools;36.0.0` (`ANDROID_HOME` o `local.properties` con `sdk.dir`).
- Usar siempre `./gradlew` (Gradle 9.9.1; AGP 9.5 no funciona con Gradle 8).

## Comandos

```bash
./gradlew assembleDebug                # APK de debug → app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease              # APK optimizado (R8), firmado con la clave de debug
./gradlew testDebugUnitTest            # tests JUnit
./gradlew lintDebug                    # lint de Android
./gradlew spotlessApply                # formatea con ktlint (spotlessCheck solo comprueba)
./gradlew spotlessCheck check          # todo lo anterior de una vez (check incluye tests y lint)
```

## Instalar por adb

```bash
./gradlew installDebug                 # o installRelease
# o a mano:
adb install -r app/build/outputs/apk/release/app-release.apk
```

Debug y release comparten `applicationId` y firma, así que una sustituye a la otra sin desinstalar. Para juzgar fluidez (tirones, animaciones) usar **release**: Compose en debug va notablemente peor.

Depuración inalámbrica (móvil y ordenador en la misma Wi‑Fi):

1. Ajustes → Opciones de desarrollador → Depuración inalámbrica → activar.
2. «Vincular dispositivo con código de vinculación» → `adb pair <ip>:<puerto-de-vinculación>` y escribir el código (solo la primera vez).
3. `adb connect <ip>:<puerto>` con el puerto de la pantalla principal de Depuración inalámbrica (no es el de vinculación y cambia cada vez).
4. `adb devices` debe listar el S26.

## Fijarlo como inicio

```bash
adb shell cmd package set-home-activity dev.jesusmolano.alisio/.MainActivity
# comprobar:
adb shell cmd role get-role-holders android.app.role.HOME
# volver al inicio anterior (Niagara; One UI Home es com.sec.android.app.launcher):
adb shell cmd role add-role-holder android.app.role.HOME bitpit.launcher
```

Verificado en el S26 con One UI 9.0 (Android 17). Si `adb devices` muestra `unauthorized`, falta aceptar en el teléfono «¿Permitir depuración por USB?»; si el diálogo no sale, revisar el Bloqueador automático de One UI.

También desde la app («Hacer predeterminado») o en Ajustes → Aplicaciones → Elegir aplicaciones predeterminadas → Aplicación de inicio.

Útiles: `adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME` (simula «inicio») y `adb logcat --pid=$(adb shell pidof dev.jesusmolano.alisio)`.

## Commits y PR

- Prohibido añadir atribución: ni `Co-Authored-By`, ni `Claude-Session` u otros enlaces de sesión, ni líneas «Generated with/by» en commits, PR o comentarios. Vale para toda sesión, también las de la nube (claude.ai/code), que no ven la configuración del PC del dueño; por eso `.claude/settings.json` del repo apaga la atribución.
- Los commits van con la identidad del dueño, no como `Claude <noreply@anthropic.com>`: `git config user.name "jesus-molano"` y `git config user.email "67583763+jesus-molano@users.noreply.github.com"` en el repo antes del primer commit, si no están ya.
- Conventional Commits en español: `tipo(ámbito): resumen`.

## Convenciones

- Un módulo `:app`; paquetes `core/` (lógica pura, sin Android, con tests), `data/`, `feature/`, `ui/` según §4 del plan.
- DI manual: `AppContainer` en `AlisioApp`. Un `ViewModel` por pantalla con `StateFlow`.
- Ajustes de Alisio: toda función nueva añade sus opciones a `Prefs` (`data/settings/AlisioSettings.kt`) y a `feature/settings/SettingsScreen.kt`. Las opciones se eligen viendo el resultado (vista previa), no leyendo una descripción.
- Room con KSP: las entidades y los DAO están en `data/db/AlisioDatabase.kt`. Al cambiar el esquema, subir `version` y añadir su `Migration` (como `MIGRATION_2_3`) en `AppContainer`; sin ella la base se borra y se pierde el dock configurado.
- Versiones solo en `gradle/libs.versions.toml`. Ninguna dependencia nueva sin justificarla. Alisio puede usar cualquier permiso o dato (red, ubicación, contactos, llamadas, calendario…) para sacarle todo el jugo al teléfono, siempre detrás de un interruptor del dueño que explica qué usa y para qué. Sin interruptor encendido, no se usa. Cuidar la batería: nada de sondeos ni trabajo en segundo plano continuo; consultar al abrir el Inicio o en eventos del sistema, y guardar el resultado un rato (ver §7 del plan).
- Textos de interfaz en el idioma del sistema: inglés en `res/values/strings.xml` y español en `res/values-es/strings.xml`, siempre los dos. Comentarios y mensajes de commit en español.
- `contentDescription` en todo lo que sea solo icono y toque mínimo de 48 dp.
- Antes de dar algo por terminado: `./gradlew spotlessCheck check assembleDebug`.
