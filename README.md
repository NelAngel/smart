# FereFit Libre

Aplicación Android nueva, sin anuncios, compatible con el reloj/pulsera de la app
original "Fere fit" (`com.czw.freefit`, V 5.6.76). El proyecto se implementa
desde cero (clean-room) a partir del comportamiento observado; no reutiliza
código, recursos gráficos, claves ni marca de la app original.

## Estado

Fase 0/1: esqueleto del proyecto y explorador BLE.

- Escaneo BLE con permisos modernos (Android 12+ y anteriores).
- Lista de dispositivos con nombre, dirección y RSSI.
- Conexión GATT y listado de servicios/características para identificar el
  protocolo real del dispositivo.
- Módulo de protocolo `FreeFitCodec` con los marcos observados y tests unitarios.
- Sin SDK de anuncios ni permisos de red en esta fase.

## Requisitos

- JDK 17
- Android SDK con plataforma 35 (Android Studio lo instala)
- Dispositivo Android con Bluetooth para probar

## Compilar

```sh
./gradlew testDebugUnitTest assembleDebug
```

El APK de depuración queda en `app/build/outputs/apk/debug/app-debug.apk`.

## Próximos pasos

1. Identificar el modelo exacto del reloj/pulsera y su familia de protocolo
   (FreeFit propio, ZK, JieLi/JL o SPP clásico).
2. Capturar los UUIDs GATT y el intercambio real de comandos con el dispositivo.
3. Implementar emparejamiento, reconexión y servicio en primer plano.
4. Sincronizar hora, batería, pasos, frecuencia cardiaca, oxígeno y sueño.
5. Añadir notificaciones, alarmas, esferas y el resto de funciones por fases.

Detalles técnicos observados en `docs/protocolo-bluetooth.md`.

## GitHub

El repositorio incluye un flujo de trabajo en `.github/workflows/android.yml`
que ejecuta tests y compila el APK de depuración en cada push.
