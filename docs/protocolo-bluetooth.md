# Protocolo Bluetooth observado

Observaciones estáticas obtenidas con REA/JADX sobre `base.apk` del XAPK
`com.czw.freefit-876_arm64-v8a.xapk`. Solo observaciones; no se ejecutó la app
ni el dispositivo. Las inferencias y los puntos pendientes se indican aparte.

## Identidad analizada

- Paquete: `com.czw.freefit` ("Fere fit"), versión `V 5.6.76` (876), minSdk 24, targetSdk 36.
- `base.apk` SHA-256: `3e3d267756dc5bc9c2e533d65cb552a8416fb27769cfba8fcc2b066ac69cc570`.
- Evidencia de paquete: `ev_32eef504ce975c98e16890bf2637be5fb91f1dd46f06411f1b7014ae41457b45`.

## Familias de dispositivo encontradas

La app original contiene varios stacks, probablemente para distintos modelos:

- **FreeFit propio**: `com.czw.freefit.device.FreeFitDevice`, comandos en
  `com.czw.freefit.device.inter.IFreeFitCommand`.
- **ZK**: `com.czw.freefit.blue.ZKSendDataUtil`, `ZKParseDataUtil` y métodos
  `...ByZk`/`...zk` dentro de `FreeFitDevice`.
- **JieLi (JL)**: SDK `com.jieli.*` (`bluetooth_connect`, `jl_bt_ota`,
  `jl_rcsp`) y clases `com.czw.freefit.device.jl`.
- **BLE genérico**: `com.czw.bluetoothlib` y `com.zwzn.fitble`.
- **SPP clásico**: `com.czw.freefit.blue.ConnectBlueDevice` usa
  `BluetoothDevice.createRfcommSocketToServiceRecord(UUID)` y streams.

Falta confirmar cuál usa el dispositivo físico.

## GATT del servicio FreeFit

UUIDs observados en el stack BLE de la app original:

| Elemento | UUID |
| --- | --- |
| Servicio FreeFit | `6E40FC00-B5A3-F393-E0A9-E50E24DCCA9E` |
| Escritura (`6E40FC20`) | `6E40FC20-B5A3-F393-E0A9-E50E24DCCA9E` |
| Notificación (`6E40FC21`) | `6E40FC21-B5A3-F393-E0A9-E50E24DCCA9E` |
| CCCD | `00002902-0000-1000-8000-00805F9B34FB` |
| Servicio JieLi detectado | `0000AE00-0000-1000-8000-00805F9B34FB` |
| Escritura JieLi | `0000AE01-0000-1000-8000-00805F9B34FB` |
| Notificación JieLi | `0000AE02-0000-1000-8000-00805F9B34FB` |

La app actual activa notificaciones del servicio FreeFit, escribe en `FC20` y
recibe tramas por `FC21`. El servicio JieLi solo se detecta para informar que
su protocolo aún no está implementado.

## Comandos FreeFit observados (`IFreeFitCommand`)

| Comando | Byte | Nombre |
| --- | --- | --- |
| 0x00 | 0 | `MEASURE_TYPE_HEART_RATE` |
| 0x01 | 1 | `MEASURE_TYPE_BLOOD_PRESSURE` |
| 0x02 | 2 | `DEVICE_RAISE`, `MEASURE_TYPE_BLOOD_OXYGEN` |
| 0x03 | 3 | `DEVICE_ALARM`, `MEASURE_TYPE_ALL`, `MEASURE_TYPE_BLOOD_SUGAR` |
| 0x04 | 4 | `DEVICE_LOSE` |
| 0x05 | 5 | `DEVICE_NAME` |
| 0x06 | 6 | `GPS_INFO`, `SHOW_GPS` |
| 0x0D | 13 | `DEVICE_REQUEST_SYNC_TIME` |
| 0x17 | 23 | `GET_DEVICE_SHOW_BODY_MEASURE` |
| 0x41 | 65 | `MUSIC_VOLUME` |
| 0x53 | 83 | `FIND_PHONE` |
| 0x54 | 84 | `CONNECTED_BT` |
| 0x55 | 85 | `CALL_PHONE` |
| 0x72 | 114 | `LOW_BATTERY` |
| 0x73 | 115 | `MSG_PUSH` |
| 0x81 | -127 | `SYNC_TIME_ANSWER` |
| 0x82 | -126 | `DEVICE_FEEDBACK_INFO_DATA` |
| 0x83 | -125 | `FUNCTION_LIST` |
| 0x85 | -123 | `ANSWER_WEATHER` |
| 0x90 | -112 | `ANSWER_WEATHER_JL` |
| 0x91 | -111 | `METRIC_SYSTEM` |
| 0x93 | -109 | `SPORT_DETAIL` |
| 0x94 | -108 | `BATTERY` |
| 0x95 | -107 | `SLEEP_DETAIL_DATA_LIST` |
| 0x96 | -106 | `DEVICE_MEASURE_DETAIL_DATA_LIST` |
| 0x97 | -105 | `DEVICE_SHOW_BODY_MEASURE` |
| 0x98 | -104 | `DIAL_SET` |
| 0x99 | -103 | `MUSIC_CONTROL` |
| 0x9B | -101 | `HISTORY_SPORT` |
| 0x9D | -99 | `SPORT_STATUS_CONTROL` |
| 0x9F | -97 | `VERSION` |
| 0xA0 | -96 | `GET_QR_CODE_INFO` |
| 0xA1 | -95 | `SET_QR_CODE_INFO` |
| 0xA2 | -94 | `CAMERA_SHOT` |
| 0xA3 | -93 | `GET_COMMON_PARAMET_INFO` |
| 0xA4 | -92 | `HEALTH_DIAGNOSIS_STATE` |
| 0xA5 | -91 | `ANSWER_WEATHER_zk` |
| 0xA6 | -90 | `HEALTH_DIAGNOSIS_UP_LOAD_DATA` |
| 0xA7 | -89 | `HEALTH_DIAGNOSIS_UP_STATE` |
| 0xA8 | -88 | `HEALTH_DIAGNOSIS_RESULT` |
| 0xA9 | -87 | `HEALTH_DIAGNOSIS_RECORD` |
| 0xAB | -85 | `GAME_SWITCH` |
| 0xAC | -84 | `GAME_DATA` |
| 0xB1 | -79 | `DEVICE_REAL_TIME_STEP_SWITCH` |
| 0xB2 | -78 | `DEVICE_REAL_TIME_DATA` |
| 0xB3 | -77 | `DEVICE_REAL_TIME_STEPS` |
| 0xB5 | -75 | `GET_ALTITUDE_INFO` |
| 0xB6 | -74 | `AI_OPUS` |
| 0xB7 | -73 | `GAME_READY` |
| 0xB9 | -71 | `WK_STRING` |
| 0xBA | -70 | `SHOW_QIBLA_DIRECTION` |
| 0xBB | -69 | `BARRAGE` |
| 0xBC | -68 | `STICKER` |
| 0xBD | -67 | `AI_OPUS_NEW` |
| 0xBE | -66 | `DEVICE_OPUS_RECORD` |
| 0xC0 | -64 | `ZWSVIBECAMERA` |
| 0xD1 | -47 | `FIND_BAND` |
| 0xDD | -35 | `GPS` |
| 0xE0 | -32 | `DEVICE_REAL_TIME_MEASURE_TYPE_SWITCH` |
| 0xE1 | -31 | `UPLOAD_REAL_TIME_HEART_RATE_DATA` |
| 0xE2 | -30 | `BODY_TEMP` |
| 0xE3 | -29 | `BODY_TEMP_RES` |
| 0xE4 | -28 | `ZK_DIAL` |
| 0xF0 | -16 | `DEVICE_ANTI_LOST` |
| 0xF3 | -13 | `ON_ALIPAY_PAGE` |
| 0xFA | -6 | `IS_OTA_STATE` |
| 0xFB | -5 | `ZWSVIBE` |

`initStart()` envía `9C 00`.

## Marcos de salida implementados

Todos los bytes son valores con signo en Java/Kotlin; aquí se muestran en
hexadecimal sin signo cuando aplica.

- **Hora/fecha** (`syncTime`): `[01][epoch 4B BE][offset 4B BE][hourFormat][languageCode][languageCode==1 ? 1 : 0]`.
  El epoch son segundos Unix y `offset` el desfase de zona en segundos. El
  código de idioma sale de `DeviceLanguageUtil.getLanguageCode` (por ejemplo
  `es`=2, `en`=0, `fr`=4, `de`=5, `pt`=3, `zh`=1).
- **Perfil** (`setUserInfo`): `[02][01][peso 2B BE redondeado][edad][altura][anchoPaso][sexo][metaPasos 4B BE]`.
- **Unidades** (`switchUnit`): `[11][!metric][!tempC][0][0]`.
- **Alarmas** (`setAlarmClock`): longitud 19 o 23 si hay 5 o más alarmas.
  `[02][03]`, hasta 3 alarmas en `[2..13]` con 4 bytes por alarma
  (`control`, `hora`, `minuto`, `repeatCode`), `[14]=cantidad`, cuarta alarma en
  `[15..18]` y quinta en `[19..22]`. La app usa `control=1/0` y
  `repeatCode=0x7F` (todos los días). Un marco con cantidad 0 se envía para
  dejar la lista vacía.
- **Ubicación** (`sendAddressToDevice`): texto recortado a 61 caracteres + `"..."`
  si supera 64. Cada `char` se convierte con `Integer.toHexString`,
  `hexStringToByteArray` y, si ocupa un solo byte, se rellena a `[0, byte]`; el
  resultado se invierte byte a byte, de modo que cada `char` UTF-16 aporta
  exactamente 2 bytes little-endian. Las tramas de 20 bytes usan cabecera:
  - primera: `[07][00][FF][FE][payload]` y después relleno;
  - intermedia (quedan más de 18 bytes): `[07][secuencia][payload]`;
  - final (quedan 18 bytes o menos): `[07][FF][payload]`.
  Cada trama transporta hasta 16 bytes en la primera y 18 en las siguientes.
  La app original envía las tramas con `postDelayed` de `100 * secuencia` ms.
- **Ajustes de control** (`setCMDSetSetting`): 20 bytes
  `[02][04][noMolestar][antiPerdida][00][00][35 dec][89 dec][00]` seguido de
  ceros cuando no están activos los temporizadores opcionales (35 = `0x23`,
  89 = `0x59`).
- **Ajustes de dispositivo** (`configDeviceSettings`): 22 bytes
  `[02][02][skype][line][longTimeSit][enableLongTimeSit][callNotice][smsNotice][weChat][qq][kakaoTalk][facebook][twitter][whatsApp][linkedIn][heartRateMonitor][handsUpScreenOn][heartRateLoopMonitor][intervalTime][instagram][otherPush][zalo+messenger]`.
  La app actual activa los bytes de notificaciones `2, 3, 6..14, 19, 20` y
  `21=3` (Zalo + Messenger) cuando las notificaciones están activadas, y `16`
  según levantar muñeca; el resto queda en cero.
- **Notificaciones del teléfono** (`sendMessage`): el texto UTF-8 se divide en
  bloques de 17 bytes y cada bloque se envía como
  `[73][índiceBloque][flagApp][hasta 17 bytes]`. El contenido es
  `título[:23 bytes] + ":" + texto[:240 bytes]`; las apps se codifican como
  WhatsApp=5, WeChat=2, SMS=1, Twitter=7, QQ=3, Facebook=6, DingTalk=4 y
  resto=8. El servicio `WatchNotificationService` de la app actual reenvía las
  notificaciones con este formato, ignorando resúmenes de grupo y su propio
  paquete.
- **Qibla** (`syncQiblaDirection`): `[BA][00][ángulo Bajo][ángulo Alto]`
  (`0xBA` = -70), con el ángulo en grados 0..359 calculado hacia la Kaaba
  (21.4225, 39.8262).
- **Navegación** (`setNaviInfo`): `[B4][icono][distancia Hi][distancia Lo][len][texto UTF-8]`
  (`0xB4` = -76), con el texto recortado a 127 bytes; no se envía si está vacío.
- **Salud femenina** (`womenHealthByJL`): 20 bytes
  `[09][díasRegla][díasCiclo][año Hi][año Lo][mes][día][1][1][1][1][avisoRegla][avisoOvulación][0...]`.
- **Anti-pérdida**: `[70][0/1]`. **Buscar pulsera**: `[51][0/1]`.
- **Consulta de batería**: `[14]`. **Versión**: `[1F]`.
- **Consulta de mediciones**: `[16][año-2000][mes][día]`.
- **Consulta de sueño**: `[15][año-2000][mes][día]`.
- **Consulta de deporte**: `[13][año-2000][mes][día]`.
- **Pasos en tiempo real**: `[31][0/1]`.
- **Medición en tiempo real**: `[60][tipo][0/1]`.

## Marcos entrantes interpretados

- `0x94` batería: `[1]` porcentaje.
- `0x9F` versión: bytes `[12]`, `[13]` y `[14]` como mayor, menor, parche.
- `0x96` detalle de medición: al menos 19 bytes; si `[1]==[2]==FF` es fin.
  Contiene dos registros: timestamp 4B BE en `[3..6]`, pulso `[7]`, SpO2
  `[10]`; segundo registro con timestamp en `[11..14]`, pulso `[15]`, SpO2
  `[18]`. Los bytes intermedios de presión arterial ya no se interpretan ni se
  muestran en la app actual.
- `0x95` detalle de sueño: al menos 15 bytes; si `[1]==[2]==FF` es fin. Dos
  segmentos: inicio 4B BE en `[3..6]`, minutos `[7]`, tipo `[8]`; segundo con
  inicio en `[9..12]`, minutos `[13]`, tipo `[14]`.
- `0xE1` pulso en tiempo real: `[1]` pulso, `[4]` SpO2, `[5]` pulso medio,
  `[6]` máximo, `[7]` mínimo. Los bytes `[2]`, `[3]` (presión) y `[8]`
  (glucosa) se ignoran en la app actual.
- `0xB3`/`0xB2` pasos en tiempo real: al menos 12 bytes y `[1]==1`; pasos 4B BE
  en `[2..5]`, calorías 2B BE en `[6..7]`, distancia 4B BE en `[8..11]`.
- `0x93` detalle de deporte: año `[1]+2000`, mes `[2]`, día `[3]`, hora `[4]`
  (`FF` = sin hora), pasos 4B BE en `[5..8]`, calorías 2B BE en `[9..10]`,
  distancia 4B BE en `[11..14]`.
- `0x81` confirmación de hora: éxito si `[1]==0`.
- `0x82` información del dispositivo: dos bytes en `[1]` y `[2]`.

## Otros marcos observados

- `FreeFitDevice.getNewPacket(String, int)` construye un paquete de notificación:
  `9A 01 <seqHi> <seqLo> <len> <payload...> <suma8>`, donde la secuencia es
  `indice + 1` y la suma es de 8 bits sobre todos los bytes anteriores al checksum.
- `SendDataUtil.addCheckSun(byte[])` añade al final dos bytes de checksum
  little-endian con la suma de los bytes sin signo.
- `ParseDataUtil.checkData(byte[])` exige al menos 3 bytes y que `data[2]` sea
  `2` o `3`.
- `ConnectBlueDevice` abre RFCOMM (`createRfcommSocketToServiceRecord`) y usa
  `InputStream`/`OutputStream`; detecta datos por un hilo y notifica con
  `CallBack`.

## Módulos locales implementados

- **Oración y Corán** (`module/prayer`): cálculo de horarios con algoritmo solar
  observado (MWL, ISNA, Egipto, Karachi, Umm al-Qura, Turquía, Londres,
  Singapur, Jafari), qibla y suras breves/tasbih sin conexión.
- **Ruido blanco** (`module/whitenoise`): síntesis PCM con `AudioTrack` de
  ruido blanco, rosa, marrón, lluvia, olas y ventilador, con volumen y
  temporizador.
- **Salud femenina** (`module/women`): predicción de ciclo, ventana fértil,
  registro e historial en preferencias locales.
- **Mapas y navegación** (`module/maps`): cálculo de distancia ortodrómica,
  rumbo, destinos guardados y envío de `setNaviInfo`.
- **Traducción e IA** (`module/ai`): traductor ES↔EN sin conexión, TTS local y
  asistente de respuestas locales.
- **Tienda de esferas** (`ui/screens/WatchFaceStoreScreen.kt`): catálogo y
  vistas previas locales; el envío de esferas al reloj sigue pendiente.

## Pendiente de verificar con el dispositivo físico

- Modelo exacto del reloj/pulsera y familia de protocolo real.
- Comportamiento real de las tramas anteriores y tiempos de respuesta.
- Semántica exacta de algunos campos de `configDeviceSettings` (los valores
  0/1 de notificaciones son la interpretación de la app actual).
- Formato completo de esferas personalizadas (`DIAL_SET`/`ZK_DIAL`), esferas
  del sistema y transmisión de imágenes.
- Recepción real de notificaciones `0x73` en el reloj (índices de bloque,
  flags de app y tiempos de 100 ms).
- Tramas de qibla (`0xBA`), navegación (`0xB4`) y salud femenina (`0x09`), y
  formato de `setPrayerTime` si se quiere enviar la configuración de oración.
- Protocolos JL/ZK, SPP clásico, OTA y diagnóstico.
- Paquetes de salud/deporte adicionales y cifrado/autenticación si existe.
