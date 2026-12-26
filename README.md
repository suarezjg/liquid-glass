# Vidrio líquido

Widget de Android 12 o superior: reloj, fecha y batería en un panel de vidrio.

## Compilar con GitHub

1. Creá un repositorio **privado** y subí todo el contenido de esta carpeta, incluida `.github`.
2. En la pestaña **Actions**, esperá a que termine "Compilar APK".
3. Entrá en esa ejecución y descargá **VidrioLiquido-APK**. Adentro del ZIP está `app-debug.apk`.

También podés abrir la carpeta con Android Studio y usar Build > Build APK.

## Instalar

1. Pasá el APK al teléfono, abrilo y permití la instalación cuando lo pida.
2. Abrí la app y tocá **Agregar a la pantalla de inicio**.
3. En Xiaomi, activá Inicio automático para la app y poné su ahorro de batería en Sin restricciones.

## Cambios rápidos

- Colores del líquido y del vidrio: `GlassPainter.java`
- Tamaño de la hora: `GlassWidget.java`
- Aviso inmediato del cargador y del nivel: `BatteryService.java`
- Formato de fecha y letra: `res/layout/glass_widget.xml`

`app/debug.keystore` es una clave de prueba con contraseña pública. Sirve para uso personal, no para publicar en Play Store.
