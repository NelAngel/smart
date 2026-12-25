# FereFit Libre

Aplicación Android nueva, sin anuncios, para usar con el reloj/pulsera de la app
original "Fere fit" (`com.czw.freefit`, V 5.6.76). El proyecto se implementa
desde cero (clean-room) a partir del comportamiento observado; no reutiliza
código, recursos gráficos, claves ni marca de la app original.

## Estado actual

La app arranca vacía: no muestra mediciones inventadas ni datos de ejemplo.
Primero pide los datos del perfil y los permisos; después muestra solo lo que
recibe del reloj.

Incluye:

- Navegación inferior: Inicio, Salud, Deporte, Reloj y Ajustes.
- Perfil inicial y editable (nombre, edad, altura, peso, sexo, meta de pasos y
  unidades), guardado en el teléfono.
- Búsqueda y conexión BLE, descubrimiento de servicios GATT y activación de
  notificaciones.
- Sincronización con el reloj al conectar:
  - inicio del protocolo y hora/fecha con zona horaria e idioma;
  - perfil de usuario;
  - ubicación (última conocida o texto guardado) y zona horaria;
  - unidades, modo no molestar, alerta anti-pérdida, levantar muñeca,
    notificaciones y vibración de búsqueda;
  - alarmas;
  - solicitud de batería, versión, mediciones, sueño, deporte y pasos en
    tiempo real.
- Cualquier cambio hecho en la app intenta enviarse al reloj en ese momento.
  Si no hay reloj conectado, queda guardado y se sincroniza en la siguiente
  conexión.
- Pantallas de salud, deporte, esferas y alarmas con estados vacíos cuando aún
  no hay datos del reloj.
- Sin SDK de anuncios y sin permisos de red.

## Límites conocidos

- El protocolo FreeFit está implementado a partir del análisis estático de la
  app original; todavía falta probarlo con un reloj físico.
- Si el reloj usa el protocolo JieLi, la app lo detecta pero informa que ese
  protocolo aún no está implementado.
- El cambio de esfera desde la app se guarda localmente, pero el envío de
  esferas al reloj todavía no está implementado y la app lo indica como paso
  no disponible.
- Las funciones de la app original que dependen de la nube o de otros módulos
  (traducción/IA, mapas y navegación, oración/Corán, ruido blanco, salud
  femenina y tienda de esferas) aún no están implementadas.
- Algunos datos (temperatura, glucosa) solo aparecerán si el reloj los envía.

## Requisitos

- JDK 17
- Android SDK con plataforma 35 (Android Studio lo instala)
- Dispositivo Android con Bluetooth para probar

## Compilar

```sh
./gradlew testDebugUnitTest assembleDebug
```

El APK de depuración queda en `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub

El repositorio incluye `.github/workflows/android.yml`, que ejecuta las pruebas
y compila el APK de depuración en cada push. No se incluyen carpetas de
compilación ni cachés locales.

Los detalles técnicos observados del protocolo están en
`docs/protocolo-bluetooth.md`.
