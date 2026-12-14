# GPS XY para Android

Aplicación Android para registrar recorridos GPS. Muestra longitud (X), latitud (Y), precisión, distancia, duración y última velocidad. Opcionalmente muestra coordenadas UTM (WGS 84).

## Requisitos

- Android 8.0 o posterior; diseñada para funcionar en un Samsung Galaxy S23.
- Para compilar: Android Studio con JDK 17 y Android SDK Platform 35. El proyecto utiliza Android Gradle Plugin 8.7.3 y Gradle 8.9.
- Para mostrar el mapa: conexión a Internet. El registro GPS puede continuar sin conexión, pero el mapa puede no estar disponible.

## Compilar e instalar

1. Abre esta carpeta como proyecto en Android Studio.
2. Instala el SDK de Android 35 si Android Studio lo solicita y configura Gradle para usar JDK 17.
3. Espera la sincronización de Gradle y conecta el teléfono con depuración USB activada, o inicia un emulador.
4. Pulsa **Run** para compilar e instalar. Para generar un APK de prueba, usa **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

También puedes compilar en Windows desde la carpeta del proyecto:

```powershell
.\gradlew.bat assembleDebug
```

El APK de prueba se genera en `app\build\outputs\apk\debug\app-debug.apk`. Para publicar en una tienda, configura una firma de lanzamiento propia; no subas el almacén de claves ni sus contraseñas a GitHub.

Para ejecutar las pruebas unitarias:

```powershell
.\gradlew.bat testDebugUnitTest
```

En Linux o macOS se puede usar `sh gradlew` en lugar de `gradlew.bat`. La primera compilación descarga Gradle y dependencias y necesita Internet.

## Uso

1. Activa la ubicación del teléfono y pulsa **Iniciar**. Autoriza la ubicación **precisa**; sin ella no se registra el recorrido. Permite también las notificaciones para ver el aviso de seguimiento.
2. Mientras se registra, el servicio de ubicación permanece activo con la pantalla apagada y muestra una notificación. La posición aparece cuando el GPS obtiene señal.
3. En **Color**, selecciona el color de los tramos siguientes. Los tramos ya registrados conservan su color. La primera línea nueva comienza en la última posición registrada.
4. Usa **Pausar** y **Reanudar** para detener y continuar el registro. No se dibuja ni se contabiliza una línea entre la posición anterior a la pausa y la primera posterior a ella.
5. **Finalizar** guarda el recorrido en el teléfono. En **Recorridos** puedes consultarlo; en **Exportar** puedes guardar una copia GPX o KML. KML conserva los colores de los tramos; GPX conserva las posiciones y las pausas, pero no los colores.
6. **Borrar** elimina el recorrido seleccionado después de pedir confirmación. Primero hay que finalizar un recorrido activo.
7. En **Opciones** puedes activar UTM, modo oscuro y ahorro de batería. El ahorro solicita ubicaciones aproximadamente cada 10 segundos y 5 metros, sujeto a Android y a la señal GPS.

La distancia y la velocidad son estimaciones y pueden variar por la precisión GPS. UTM no está disponible fuera de las latitudes 80° sur a 84° norte. Al consultar un recorrido anterior se muestran su última posición y velocidad, no la ubicación actual.

Android o la configuración de batería del teléfono pueden interrumpir el servicio. Si la aplicación informa de una interrupción, pulsa **Reanudar**; el registro no se reinicia automáticamente después de reiniciar el teléfono o forzar la detención. El tiempo mostrado puede incluir parte de una interrupción inesperada. Evita usar este registro como única herramienta de seguridad o navegación.

## Privacidad y servicios

Los recorridos y ajustes se almacenan localmente y no se envían a un servidor de la aplicación. Al desinstalarla se eliminan sus datos locales; exporta antes los recorridos que quieras conservar. Los archivos exportados se guardan en la ubicación que elijas.

El mapa usa Leaflet 1.9.4 incluido en la aplicación y teselas de [OpenStreetMap](https://www.openstreetmap.org/copyright). Al consultar el mapa, el servidor de teselas recibe solicitudes que revelan la dirección IP y el área aproximada visualizada; consulta su [política de uso](https://operations.osmfoundation.org/policies/tiles/). La disponibilidad y las condiciones del servicio pueden cambiar. Leaflet incluye su licencia en `app\src\main\assets\LEAFLET-LICENSE.txt`.

No se necesita clave de API. Antes de publicar el proyecto o distribuir la aplicación, revisa las condiciones de los servicios, el identificador `com.example.gpsxy`, la licencia que quieras aplicar a tu propio código y los requisitos de privacidad de la plataforma de distribución.
