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
  notificaciones. La tarjeta de conexión de la pestaña Reloj se ha renovado con
  estado visual, icono, dirección, última sincronización y acciones claras.
- **Notificaciones del teléfono al reloj**: servicio de escucha de
  notificaciones (`NotificationListenerService`) que reenvía título y texto al
  reloj mediante tramas `0x73` en bloques de 17 bytes. En la pestaña Reloj se
  muestra el estado del acceso a notificaciones y un botón para concederlo.
- **Ubicación corregida**: comprueba permisos y si los servicios de ubicación
  están activos, solicita una posición fresca con timeout, usa la última
  ubicación conocida como respaldo, guarda coordenadas y etiqueta, y envía al
  reloj la ubicación y la dirección de la qibla.
- Sincronización con el reloj al conectar:
  - inicio del protocolo y hora/fecha con zona horaria e idioma;
  - perfil de usuario;
  - ubicación (última conocida o texto guardado), qibla y zona horaria;
  - unidades, modo no molestar, alerta anti-pérdida, levantar muñeca,
    notificaciones (todos los indicadores de apps observados) y vibración de
    búsqueda;
  - alarmas;
  - salud femenina (si hay fecha de inicio configurada);
  - solicitud de batería, versión, mediciones, sueño, deporte y pasos en
    tiempo real.
- Cualquier cambio hecho en la app intenta enviarse al reloj en ese momento.
  Si no hay reloj conectado, queda guardado y se sincroniza en la siguiente
  conexión. Se mantienen **Sincronizar ahora** y **Pedir mediciones**.
- Pantallas de salud, deporte, esferas y alarmas con estados vacíos cuando aún
  no hay datos del reloj.
- Métricas eliminadas: **presión arterial, temperatura y glucosa** ya no se
  muestran, guardan ni interpretan; Salud conserva pulso, oxígeno, peso, sueño,
  pasos y calorías.
- Módulos de la app original implementados en local y accesibles desde
  Ajustes → Módulos:
  - **Oración y Corán**: horarios de oración sin conexión con varios métodos de
    cálculo, dirección de qibla (envío de trama al reloj), suras breves y
    contador de tasbih.
  - **Ruido blanco**: ruido blanco, rosa, marrón, lluvia, olas y ventilador
    sintetizados con `AudioTrack`, volumen y temporizador.
  - **Salud femenina**: configuración del ciclo, predicciones, ventana fértil,
    registro diario e historial local; envía la trama de salud femenina al
    reloj al guardar.
  - **Tienda de esferas**: catálogo local con vistas previas dibujadas y
    paletas de color personalizables por esfera.
  - **Mapas y navegación**: coordenadas de origen y destino, destinos
    guardados, distancia, rumbo, tiempo estimado a pie, envío de indicación al
    reloj y apertura en la app de mapas del sistema.
  - **Traducción e IA**: traductor sin conexión español↔inglés con frases
    útiles, reproducción por voz (TTS) y asistente local que responde sobre la
    hora, fecha, datos del reloj y ubicación.
- Sin SDK de anuncios y sin permisos de red.

## Límites conocidos

- El protocolo FreeFit está implementado a partir del análisis estático de la
  app original; todavía falta probarlo con un reloj físico.
- Si el reloj usa el protocolo JieLi, la app lo detecta pero informa que ese
  protocolo aún no está implementado.
- El cambio de esfera desde la app se guarda localmente, pero el envío de
  esferas al reloj todavía no está implementado y la app lo indica como paso
  no disponible.
- El acceso a notificaciones debe concederse manualmente en los ajustes del
  teléfono; sin ese permiso el servicio no recibe avisos.
- Traducción y asistente funcionan sin conexión con un diccionario/frasebook y
  respuestas locales; no se ha replicado la IA en la nube ni el reconocimiento
  de voz de la app original.
- Los horarios de oración son estimaciones calculadas en el teléfono y no
  sustituyen a una tabla oficial; no incluyen aviso de adhan.
- El envío de salud femenina, navegación y qibla usa el formato observado en la
  app original y queda pendiente de verificar con el dispositivo físico.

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
